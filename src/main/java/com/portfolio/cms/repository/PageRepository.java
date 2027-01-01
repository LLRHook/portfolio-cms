package com.portfolio.cms.repository;

import com.portfolio.cms.domain.Page;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PageRepository extends JpaRepository<Page, Long> {

    Optional<Page> findBySlug(String slug);

    @EntityGraph(attributePaths = "contentBlocks")
    Optional<Page> findBySlugAndPublished(String slug, Boolean published);

    List<Page> findByPublishedOrderByCreatedAtDesc(Boolean published);

    List<Page> findAllByOrderByCreatedAtDesc();

    interface MenuItem {
        String getSlug();
        String getNavigationLabel();
    }

    @Query("""
            select p.slug as slug, p.navigationLabel as navigationLabel from Page p
            where p.published = true and (p.navigationLabel is not null or p.slug = 'home')
            order by p.createdAt, p.id
            """)
    List<MenuItem> findMenuItems();

    boolean existsBySlug(String slug);

    Optional<Page> findByDraftOfId(Long id);

    boolean existsByDraftOfId(Long id);

    @EntityGraph(attributePaths = "contentBlocks")
    Optional<Page> findWithBlocksById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Page p where p.id = :id")
    Optional<Page> lockPage(@Param("id") Long id);

    @Modifying
    @Query("delete from Page p where p.id = :id and p.revision = :revision")
    int removeLockedPage(@Param("id") Long id, @Param("revision") long revision);

    // A block edit also invalidates a comparison which is open in another tab.
    @Modifying
    @Query("update Page p set p.revision = p.revision + 1, p.updatedAt = local datetime where p.id = :id")
    int recordBlockChange(@Param("id") Long id);

    @Modifying
    @Query("delete from Page p where p.id = :id and p.published = false and p.draftOfId is not null")
    int removeWorkingCopy(@Param("id") Long id);
}
