package com.portfolio.cms.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "pages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Page {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String slug;

    @Column(nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PageTemplate template;

    @Column(length = 500)
    private String metaDescription;

    @Column(nullable = false)
    @Builder.Default
    private Boolean published = true;

    @Column(length = 48)
    private String navigationLabel;

    @Version
    private long revision;

    // A working copy has its own blocks and a reserved internal slug. Normal
    // unpublished pages keep their unique public slug and have no draftOfId.
    @Column(unique = true)
    private Long draftOfId;

    private String proposedSlug;

    public String getEditorSlug() {
        return draftOfId == null ? slug : proposedSlug;
    }

    @OneToMany(mappedBy = "page", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("sortOrder ASC")
    @Builder.Default
    private List<ContentBlock> contentBlocks = new ArrayList<>();

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public void addBlock(ContentBlock block) {
        contentBlocks.add(block);
        block.setPage(this);
    }

    public void removeBlock(ContentBlock block) {
        contentBlocks.remove(block);
        block.setPage(null);
    }
}
