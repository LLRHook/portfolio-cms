package com.portfolio.cms.service;

import com.portfolio.cms.domain.BlockType;
import com.portfolio.cms.domain.ContentBlock;
import com.portfolio.cms.domain.Page;
import com.portfolio.cms.domain.PageTemplate;
import com.portfolio.cms.exception.EditorialConflict;
import com.portfolio.cms.exception.PageNotFoundException;
import com.portfolio.cms.repository.ContentBlockRepository;
import com.portfolio.cms.repository.PageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

@Service
@RequiredArgsConstructor
@Transactional
public class PageService {

    private final PageRepository pageRepository;
    private final ContentBlockRepository contentBlockRepository;
    private final SiteNavigation navigation;

    // Page operations

    @Transactional(readOnly = true)
    public List<Page> findAll() {
        return pageRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public Optional<Page> findById(Long id) {
        return pageRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public Page preview(Long id) {
        return pageRepository.findWithBlocksById(id).orElseThrow(() -> new PageNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public Optional<Page> findBySlug(String slug) {
        return pageRepository.findBySlug(slug);
    }

    @Transactional(readOnly = true)
    public Optional<Page> findPublishedBySlug(String slug) {
        return pageRepository.findBySlugAndPublished(slug, true);
    }

    @Transactional(readOnly = true)
    public long count() {
        return pageRepository.count();
    }

    static void validateSlug(String slug) {
        if (slug == null || !slug.matches("[a-z0-9-]{1,255}")
                || List.of("admin", "login", "logout", "error").contains(slug)) {
            throw new EditorialConflict("Use a unique page address with lowercase letters, numbers and hyphens.");
        }
    }

    private static String menuLabel(String label) {
        if (label == null || label.isBlank()) return null;
        if (label.strip().length() > 48) throw new EditorialConflict("Shorten the menu label to 48 characters.");
        return label.strip();
    }

    public Page create(String title, String slug, PageTemplate template, String metaDescription, Boolean published) {
        return create(title, slug, template, metaDescription, published, null);
    }

    public Page create(String title, String slug, PageTemplate template, String metaDescription, Boolean published,
                       String navigationLabel) {
        validateSlug(slug);
        Page page = Page.builder()
                .title(title)
                .slug(slug)
                .template(template)
                .metaDescription(metaDescription)
                .published(published)
                .navigationLabel(menuLabel(navigationLabel))
                .build();
        if (page.getPublished()) navigation.changed();
        return pageRepository.save(page);
    }

    public Page update(Long id, String title, String slug, PageTemplate template, String metaDescription, Boolean published) {
        return update(id, title, slug, template, metaDescription, published, null);
    }

    public Page update(Long id, String title, String slug, PageTemplate template, String metaDescription, Boolean published,
                       String navigationLabel) {
        validateSlug(slug);
        Page page = pageRepository.lockPage(id).orElseThrow(() -> new PageNotFoundException(id));
        if (page.getDraftOfId() != null) {
            if (Boolean.TRUE.equals(published)) {
                throw new EditorialConflict("Compare the draft with the current page before publishing.");
            }
            page.setProposedSlug(slug);
        } else {
            if (page.getPublished() && !published) requireNoDraft(id);
            page.setSlug(slug);
        }
        if (page.getPublished() || published) navigation.changed();
        if (navigationLabel != null) page.setNavigationLabel(menuLabel(navigationLabel));
        page.setTitle(title);
        page.setTemplate(template);
        page.setMetaDescription(metaDescription);
        page.setPublished(published);

        return pageRepository.save(page);
    }

    public void delete(Long id) {
        Page page = pageRepository.lockPage(id).orElseThrow(() -> new PageNotFoundException(id));
        requireNoDraft(id);
        if (page.getPublished()) navigation.changed();
        // The page lock serializes block edits. Let the database remove the
        // saved versions without materializing every block in the session.
        contentBlockRepository.clearBlocks(id);
        if (pageRepository.removeLockedPage(id, page.getRevision()) != 1) {
            throw new EditorialConflict("The page changed. Refresh before removing it.");
        }
    }

    private void requireNoDraft(Long id) {
        if (pageRepository.existsByDraftOfId(id)) {
            throw new EditorialConflict("Publish or discard the working copy before removing the live page.");
        }
    }

    @Transactional(readOnly = true)
    public boolean slugExists(String slug) {
        return pageRepository.existsBySlug(slug);
    }

    @Transactional(readOnly = true)
    public boolean slugExistsForOther(String slug, Long excludeId) {
        return pageRepository.findBySlug(slug)
                .filter(existing -> !existing.getId().equals(excludeId))
                .filter(existing -> !pageRepository.findById(excludeId)
                        .map(page -> existing.getId().equals(page.getDraftOfId())).orElse(false))
                .isPresent();
    }

    // Block operations

    @Transactional(readOnly = true)
    public List<ContentBlock> getBlocksForPage(Long pageId) {
        return contentBlockRepository.findByPageIdOrderBySortOrderAsc(pageId);
    }

    @Transactional(readOnly = true)
    public Optional<ContentBlock> findBlockById(Long blockId) {
        return contentBlockRepository.findById(blockId);
    }

    public ContentBlock addBlock(Long pageId, BlockType blockType, String content) {
        recordChange(pageId);
        Page page = pageRepository.getReferenceById(pageId);

        Integer maxOrder = contentBlockRepository.findMaxSortOrderByPageId(pageId);

        ContentBlock block = ContentBlock.builder()
                .page(page)
                .blockType(blockType)
                .content(content)
                .sortOrder(maxOrder + 1)
                .build();

        return contentBlockRepository.save(block);
    }

    public ContentBlock updateBlock(Long blockId, BlockType blockType, String content) {
        ContentBlock block = contentBlockRepository.findById(blockId)
                .orElseThrow(() -> new EditorialConflict("The block no longer exists. Reload the page."));

        recordChange(block.getPage().getId());
        block.setBlockType(blockType);
        block.setContent(content);

        return contentBlockRepository.save(block);
    }

    public void deleteBlock(Long blockId) {
        ContentBlock block = contentBlockRepository.findById(blockId)
                .orElseThrow(() -> new EditorialConflict("This block was already removed."));
        recordChange(block.getPage().getId());
        contentBlockRepository.delete(block);
    }

    private void recordChange(Long id) {
        if (pageRepository.recordBlockChange(id) != 1) {
            throw new EditorialConflict("This page has changed. Return to the list before editing.");
        }
    }

    public Long moveBlockUp(Long blockId) {
        return moveBlock(blockId, contentBlockRepository::findFirstByPageIdAndSortOrderLessThanOrderBySortOrderDesc);
    }

    public Long moveBlockDown(Long blockId) {
        return moveBlock(blockId, contentBlockRepository::findFirstByPageIdAndSortOrderGreaterThanOrderBySortOrderAsc);
    }

    private Long moveBlock(Long blockId, BiFunction<Long, Integer, Optional<ContentBlock>> findNeighbor) {
        ContentBlock block = contentBlockRepository.findById(blockId)
                .orElseThrow(() -> new EditorialConflict("The block no longer exists. Reload the page."));
        Long pageId = block.getPage().getId();
        Integer order = block.getSortOrder();

        // Sort positions can have gaps after deletion. Both entities are managed in this transaction.
        findNeighbor.apply(pageId, order).ifPresent(neighbor -> {
            recordChange(pageId);
            block.setSortOrder(neighbor.getSortOrder());
            neighbor.setSortOrder(order);
        });
        return pageId;
    }
}
