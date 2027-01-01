package com.portfolio.cms.repository;

import com.portfolio.cms.domain.PageVersion;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Append-only under the page's existing publish lock. H2 owns dependent deletes. */
public interface PageVersionRepository extends Repository<PageVersion, Long> {
    List<PageVersion> findByPageIdAndIdLessThanOrderByIdDesc(Long pageId, Long before, Limit limit);

    Optional<PageVersion> findByIdAndPageId(Long id, Long pageId);

    @EntityGraph(attributePaths = "blocks")
    Optional<PageVersion> findWithBlocksByIdAndPageId(Long id, Long pageId);

    @Modifying
    @Query(value = """
            insert into page_versions (page_id, source_revision, saved_at, block_count, title, slug,
                                       template, navigation_label, meta_description)
            select p.id, p.revision, current_timestamp,
                   (select count(*) from content_blocks b where b.page_id = p.id),
                   p.title, p.slug, p.template, p.navigation_label, p.meta_description
            from pages p
            where p.id = :id and p.published = true
              and not exists (select 1 from page_versions v
                              where v.page_id = p.id and v.source_revision = p.revision)
            """, nativeQuery = true)
    int saveSettings(@Param("id") Long pageId);

    @Modifying
    @Query(value = """
            insert into page_version_blocks (version_id, block_type, content, sort_order)
            select v.id, b.block_type, b.content, b.sort_order
            from page_versions v join content_blocks b on b.page_id = v.page_id
            where v.page_id = :id and v.source_revision = :revision
            order by b.sort_order, b.id
            """, nativeQuery = true)
    int saveBlocks(@Param("id") Long pageId, @Param("revision") long revision);

    @Modifying
    @Query(value = """
            insert into content_blocks (page_id, block_type, content, sort_order, created_at, updated_at)
            select :draft, block_type, content, sort_order, current_timestamp, current_timestamp
            from page_version_blocks where version_id = :version
            order by sort_order, id
            """, nativeQuery = true)
    int restoreBlocks(@Param("version") Long versionId, @Param("draft") Long draftId);
}
