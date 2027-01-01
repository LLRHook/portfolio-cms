package com.portfolio.cms.repository;

import com.portfolio.cms.domain.Page;
import org.springframework.data.jpa.repository.EntityGraph;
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

    boolean existsBySlug(String slug);
}
