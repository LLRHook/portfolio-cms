package com.portfolio.cms.service;

import com.portfolio.cms.domain.Page;
import com.portfolio.cms.domain.PageVersion;
import com.portfolio.cms.exception.EditorialConflict;
import com.portfolio.cms.exception.PageNotFoundException;
import com.portfolio.cms.repository.ContentBlockRepository;
import com.portfolio.cms.repository.PageRepository;
import com.portfolio.cms.repository.PageVersionRepository;
import org.springframework.data.domain.Limit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Keeps editing separate from the one-query public read path. */
@Service
@Transactional
@RequiredArgsConstructor
public class PublishingService {
    private static final int HISTORY_SIZE = 12;

    private final PageRepository pages;
    private final PageVersionRepository versions;
    private final ContentBlockRepository blocks;
    private final SiteNavigation navigation;

    public record Review(Page draft, Page live) {}
    public record History(Page live, Long draftId, List<PageVersion> entries, Long olderThan, boolean latest) {}
    public record PastReview(Review review, PageVersion version, Long draftId) {}

    private Page preview(Long id) {
        return pages.findWithBlocksById(id).orElseThrow(() -> new PageNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public Review review(Long id) {
        Page draft = preview(id);
        requireDraft(draft);
        Page live = draft.getDraftOfId() == null ? null : preview(draft.getDraftOfId());
        return new Review(draft, live);
    }

    public Long startDraft(Long liveId) {
        // Serialize two editors opening a draft for the same live page.
        Page live = lock(liveId);
        if (!live.getPublished() || live.getDraftOfId() != null) {
            throw new EditorialConflict("Start a working copy from a published page.");
        }
        return pages.findByDraftOfId(liveId).map(Page::getId).orElseGet(() -> {
            Page copy = createCopy(liveId, live);
            blocks.copyBlocks(liveId, copy.getId());
            return copy.getId();
        });
    }

    private Page createCopy(Long liveId, Page source) {
        Page copy = Page.builder()
                .title(source.getTitle())
                .slug("_draft-" + liveId)
                .draftOfId(liveId)
                .proposedSlug(source.getSlug())
                .template(source.getTemplate())
                .navigationLabel(source.getNavigationLabel())
                .metaDescription(source.getMetaDescription())
                .published(false)
                .build();
        return pages.saveAndFlush(copy);
    }

    private Long draftId(Long id) {
        return pages.findByDraftOfId(id).map(Page::getId).orElse(null);
    }

    @Transactional(readOnly = true)
    public History history(Long id, Long before) {
        Page live = pages.findById(id).orElseThrow(() -> new PageNotFoundException(id));
        requireLive(live);
        var rows = versions.findByPageIdAndIdLessThanOrderByIdDesc(id,
                before == null ? Long.MAX_VALUE : before, Limit.of(HISTORY_SIZE + 1));
        boolean more = rows.size() > HISTORY_SIZE;
        var entries = List.copyOf(rows.subList(0, Math.min(rows.size(), HISTORY_SIZE)));
        return new History(live, draftId(id), entries, more ? entries.getLast().getId() : null, before == null);
    }

    @Transactional(readOnly = true)
    public PastReview compareVersion(Long id, Long versionId) {
        Page live = preview(id);
        requireLive(live);
        var version = versions.findWithBlocksByIdAndPageId(versionId, id)
                .orElseThrow(PublishingService::unavailable);
        if (version.getBlocks().size() != version.getBlockCount()) throw incomplete();
        return new PastReview(new Review(version.comparisonPage(), live), version, draftId(id));
    }

    public boolean checkpoint(Long id, long liveRevision) {
        Page live = lock(id);
        requireLive(live);
        checkRevision(live, liveRevision);
        return remember(live);
    }

    private boolean remember(Page live) {
        // Save a manual checkpoint and a later publication of the same
        // revision only once. Both inserts share the publisher transaction.
        if (versions.saveSettings(live.getId()) == 0) return false;
        versions.saveBlocks(live.getId(), live.getRevision());
        return true;
    }

    public Long restoreDraft(Long id, Long versionId, long liveRevision) {
        Page live = lock(id);
        requireLive(live);
        checkRevision(live, liveRevision);
        if (pages.existsByDraftOfId(id)) {
            throw new EditorialConflict("A draft already exists. Review or discard it before restoring a version.");
        }
        var version = versions.findByIdAndPageId(versionId, id).orElseThrow(PublishingService::unavailable);
        Page draft = createCopy(id, version.settings());
        if (versions.restoreBlocks(versionId, draft.getId()) != version.getBlockCount()) {
            throw incomplete();
        }
        return draft.getId();
    }

    private static void requireLive(Page page) {
        if (!page.getPublished() || page.getDraftOfId() != null) throw unavailable();
    }

    private static EditorialConflict incomplete() {
        return new EditorialConflict("This version is incomplete. No draft was created.");
    }

    private static EditorialConflict unavailable() {
        return new EditorialConflict("This version is unavailable for the selected live page.");
    }

    public Long publish(Long draftId, long draftRevision, Long liveRevision) {
        Page draft = lock(draftId);
        requireDraft(draft);
        checkRevision(draft, draftRevision);
        PageService.validateSlug(draft.getEditorSlug());
        if (draft.getDraftOfId() == null) {
            draft.setPublished(true);
            navigation.changed();
            return draftId;
        }

        Page live = lock(draft.getDraftOfId());
        checkRevision(live, liveRevision);
        if (!live.getPublished()) throw changed();
        if (!live.getSlug().equals(draft.getEditorSlug()) && pages.existsBySlug(draft.getEditorSlug())) {
            throw new EditorialConflict("This address is taken. Edit the draft and choose another.");
        }

        remember(live);

        // Keep the original page identity and timestamp, even after a rename.
        // New block identities prevent a stale draft form from editing live content.
        live.setSlug(draft.getEditorSlug());
        live.setTitle(draft.getTitle());
        live.setNavigationLabel(draft.getNavigationLabel());
        navigation.changed();
        live.setTemplate(draft.getTemplate());
        live.setMetaDescription(draft.getMetaDescription());
        pages.flush();
        blocks.clearBlocks(live.getId());
        blocks.copyBlocks(draftId, live.getId());
        if (pages.recordBlockChange(live.getId()) != 1) throw changed();
        removeCopy(draftId);
        return live.getId();
    }

    public void discard(Long id, long revision) {
        Page draft = lock(id);
        requireDraft(draft);
        checkRevision(draft, revision);
        if (draft.getDraftOfId() == null) {
            throw new EditorialConflict("Use the page list to delete an unpublished page.");
        }
        removeCopy(id);
    }

    private void removeCopy(Long id) {
        blocks.clearBlocks(id);
        if (pages.removeWorkingCopy(id) != 1) throw changed();
    }

    private Page lock(Long id) {
        return pages.lockPage(id).orElseThrow(PublishingService::changed);
    }

    private static void requireDraft(Page page) {
        if (page.getPublished()) throw new EditorialConflict("This page is already published.");
    }

    private static void checkRevision(Page page, Long expected) {
        if (expected == null || page.getRevision() != expected) throw changed();
    }

    private static EditorialConflict changed() {
        return new EditorialConflict("The page changed since your review. Compare the latest versions and try again.");
    }
}
