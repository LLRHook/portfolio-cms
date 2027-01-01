package com.portfolio.cms.service;

import com.portfolio.cms.domain.Page;
import com.portfolio.cms.exception.EditorialConflict;
import com.portfolio.cms.exception.PageNotFoundException;
import com.portfolio.cms.repository.ContentBlockRepository;
import com.portfolio.cms.repository.PageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps editing separate from the one-query public read path. */
@Service
@Transactional
@RequiredArgsConstructor
public class PublishingService {
    private final PageRepository pages;
    private final ContentBlockRepository blocks;
    private final SiteNavigation navigation;

    public record Review(Page draft, Page live) {}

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
            Page copy = Page.builder()
                    .title(live.getTitle())
                    .slug("_draft-" + liveId)
                    .draftOfId(liveId)
                    .proposedSlug(live.getSlug())
                    .template(live.getTemplate())
                    .navigationLabel(live.getNavigationLabel())
                    .metaDescription(live.getMetaDescription())
                    .published(false)
                    .build();
            pages.saveAndFlush(copy);
            blocks.copyBlocks(liveId, copy.getId());
            return copy.getId();
        });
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
