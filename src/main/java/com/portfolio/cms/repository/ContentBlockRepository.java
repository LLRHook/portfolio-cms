package com.portfolio.cms.repository;

import com.portfolio.cms.domain.ContentBlock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContentBlockRepository extends JpaRepository<ContentBlock, Long> {

    List<ContentBlock> findByPageIdOrderBySortOrderAsc(Long pageId);

    Optional<ContentBlock> findFirstByPageIdAndSortOrderLessThanOrderBySortOrderDesc(Long pageId, Integer sortOrder);

    Optional<ContentBlock> findFirstByPageIdAndSortOrderGreaterThanOrderBySortOrderAsc(Long pageId, Integer sortOrder);

    @Modifying
    @Query("UPDATE ContentBlock cb SET cb.sortOrder = cb.sortOrder + 1 WHERE cb.page.id = :pageId AND cb.sortOrder >= :fromOrder")
    void incrementSortOrderFrom(@Param("pageId") Long pageId, @Param("fromOrder") Integer fromOrder);

    // H2 assigns independent identities so an old edit form can never target
    // a block on the replacement page. Neither operation loads the collection.
    @Modifying
    @Query(value = """
            insert into content_blocks (page_id, block_type, content, sort_order, created_at, updated_at)
            select :target, block_type, content, sort_order, current_timestamp, current_timestamp
            from content_blocks where page_id = :source
            """, nativeQuery = true)
    int copyBlocks(@Param("source") Long source, @Param("target") Long target);

    @Modifying
    @Query("delete from ContentBlock c where c.page.id = :id")
    int clearBlocks(@Param("id") Long id);

    @Query("SELECT COALESCE(MAX(cb.sortOrder), 0) FROM ContentBlock cb WHERE cb.page.id = :pageId")
    Integer findMaxSortOrderByPageId(@Param("pageId") Long pageId);
}
