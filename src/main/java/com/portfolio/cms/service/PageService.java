package com.portfolio.cms.service;

import com.portfolio.cms.domain.BlockType;
import com.portfolio.cms.domain.ContentBlock;
import com.portfolio.cms.domain.Page;
import com.portfolio.cms.domain.PageTemplate;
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

    public Page create(String title, String slug, PageTemplate template, String metaDescription, Boolean published) {
        Page page = Page.builder()
                .title(title)
                .slug(slug)
                .template(template)
                .metaDescription(metaDescription)
                .published(published)
                .build();
        return pageRepository.save(page);
    }

    public Page update(Long id, String title, String slug, PageTemplate template, String metaDescription, Boolean published) {
        Page page = pageRepository.findById(id)
                .orElseThrow(() -> new PageNotFoundException(id));

        page.setTitle(title);
        page.setSlug(slug);
        page.setTemplate(template);
        page.setMetaDescription(metaDescription);
        page.setPublished(published);

        return pageRepository.save(page);
    }

    public void delete(Long id) {
        pageRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public boolean slugExists(String slug) {
        return pageRepository.existsBySlug(slug);
    }

    @Transactional(readOnly = true)
    public boolean slugExistsForOther(String slug, Long excludeId) {
        Optional<Page> existing = pageRepository.findBySlug(slug);
        return existing.isPresent() && !existing.get().getId().equals(excludeId);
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
        Page page = pageRepository.findById(pageId)
                .orElseThrow(() -> new PageNotFoundException(pageId));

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
                .orElseThrow(() -> new RuntimeException("Block not found: " + blockId));

        block.setBlockType(blockType);
        block.setContent(content);

        return contentBlockRepository.save(block);
    }

    public void deleteBlock(Long blockId) {
        contentBlockRepository.deleteById(blockId);
    }

    public Long moveBlockUp(Long blockId) {
        return moveBlock(blockId, contentBlockRepository::findFirstByPageIdAndSortOrderLessThanOrderBySortOrderDesc);
    }

    public Long moveBlockDown(Long blockId) {
        return moveBlock(blockId, contentBlockRepository::findFirstByPageIdAndSortOrderGreaterThanOrderBySortOrderAsc);
    }

    private Long moveBlock(Long blockId, BiFunction<Long, Integer, Optional<ContentBlock>> findNeighbor) {
        ContentBlock block = contentBlockRepository.findById(blockId)
                .orElseThrow(() -> new RuntimeException("Block not found: " + blockId));
        Long pageId = block.getPage().getId();
        Integer order = block.getSortOrder();

        // Sort positions can have gaps after deletion. Both entities are managed in this transaction.
        findNeighbor.apply(pageId, order).ifPresent(neighbor -> {
            block.setSortOrder(neighbor.getSortOrder());
            neighbor.setSortOrder(order);
        });
        return pageId;
    }
}
