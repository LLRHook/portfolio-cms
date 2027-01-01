package com.portfolio.cms.domain;

import jakarta.persistence.*;
import lombok.Getter;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;
import java.util.List;

/** A private copy of a particular live revision, never part of the public page table. */
@Entity
@Immutable
@Getter
@Table(name = "page_versions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"page_id", "source_revision"}),
        indexes = @Index(name = "idx_version_history", columnList = "page_id, id"))
public class PageVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "page_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Page page;

    @Column(name = "source_revision", nullable = false)
    private long sourceRevision;

    @Column(name = "saved_at", nullable = false)
    private LocalDateTime savedAt;

    @Column(name = "block_count", nullable = false)
    private int blockCount;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PageTemplate template;

    @Column(name = "navigation_label", length = 48)
    private String navigationLabel;

    @Column(name = "meta_description", length = 500)
    private String metaDescription;

    @OneToMany(mappedBy = "version", fetch = FetchType.LAZY)
    @OrderBy("sortOrder ASC, id ASC")
    private List<VersionBlock> blocks;

    public Page settings() {
        return Page.builder().title(title).slug(slug).template(template)
                .navigationLabel(navigationLabel).metaDescription(metaDescription)
                .published(false).build();
    }

    /** Build a transient comparison only when the editor opens this version. */
    public Page comparisonPage() {
        Page page = settings();
        for (VersionBlock block : blocks) {
            page.addBlock(ContentBlock.builder().blockType(block.getBlockType())
                    .content(block.getContent()).sortOrder(block.getSortOrder()).build());
        }
        return page;
    }
}
