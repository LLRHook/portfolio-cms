package com.portfolio.cms;

import com.portfolio.cms.domain.BlockType;
import com.portfolio.cms.domain.ContentBlock;
import com.portfolio.cms.domain.Page;
import com.portfolio.cms.domain.PageTemplate;
import com.portfolio.cms.exception.EditorialConflict;
import com.portfolio.cms.repository.PageRepository;
import com.portfolio.cms.service.PageService;
import com.portfolio.cms.service.PublishingService;
import com.portfolio.cms.service.SiteNavigation;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest(classes = PageOperationsTest.Config.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
            "spring.datasource.url=jdbc:h2:mem:page_operations",
            "spring.jpa.properties.hibernate.generate_statistics=true",
            "spring.jpa.open-in-view=false"
        })
class PublishingServiceTest {
    @Autowired private PageRepository pages;
    @Autowired private SiteNavigation navigation;
    @Autowired private PageService editor;
    @Autowired private PublishingService publisher;
    @Autowired private EntityManagerFactory factory;
    private Statistics stats;

    @BeforeEach
    void reset() {
        pages.deleteAll();
        stats = factory.unwrap(SessionFactory.class).getStatistics();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 100, 1000})
    void copyReviewAndPublishUseBoundedStatementsAndFreshIds(int size) {
        Page live = fixture(size);
        Long id = live.getId();
        stats.clear();
        Long draft = publisher.startDraft(id);
        long copied = stats.getPrepareStatementCount();
        assertThat(copied).isLessThanOrEqualTo(5);
        assertThat(stats.getEntityLoadCount()).isOne();

        stats.clear();
        var review = publisher.review(draft);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(2);
        assertThat(review.draft().getEditorSlug()).isEqualTo("original");
        assertThat(review.draft().getContentBlocks()).hasSize(size);
        assertThat(review.draft().getContentBlocks()).extracting(ContentBlock::getContent)
                .containsExactlyElementsOf(review.live().getContentBlocks().stream().map(ContentBlock::getContent).toList());
        assertThat(editor.findPublishedBySlug(review.draft().getSlug())).isEmpty();
        assertThat(editor.slugExistsForOther("original", draft)).isFalse();

        stats.clear();
        Long result = publisher.publish(draft, review.draft().getRevision(), review.live().getRevision());
        long replaced = stats.getPrepareStatementCount();
        assertThat(replaced).isLessThanOrEqualTo(9);
        assertThat(stats.getEntityLoadCount()).isEqualTo(2);
        System.out.printf("REVIEW blocks=%d copy=%d compare=2 replace=%d loadedOnReplace=%d%n",
                size, copied, replaced, stats.getEntityLoadCount());

        assertThat(result).isEqualTo(id);
        assertThat(pages.count()).isOne();
        assertThat(pages.findById(draft)).isEmpty();
        var after = editor.findPublishedBySlug("original").orElseThrow();
        assertThat(after.getContentBlocks()).hasSize(size);
        assertThat(after.getContentBlocks()).extracting(ContentBlock::getSortOrder)
                .containsExactlyElementsOf(review.live().getContentBlocks().stream().map(ContentBlock::getSortOrder).toList());
        if (size > 0) {
            assertThat(after.getContentBlocks().getFirst().getId())
                    .isNotIn(review.live().getContentBlocks().getFirst().getId(),
                            review.draft().getContentBlocks().getFirst().getId());
        }
        assertThatThrownBy(() -> publisher.publish(draft, 0, 0L)).isInstanceOf(EditorialConflict.class);
    }

    @Test
    void changesToTheCopyArePrivateAndDeliveredTogether() {
        Page live = fixture(3);
        Long draft = publisher.startDraft(live.getId());
        assertThat(publisher.startDraft(live.getId())).isEqualTo(draft);
        var copy = editor.getBlocksForPage(draft);
        editor.update(draft, "Ready", "new-slug", PageTemplate.FULL_WIDTH, "Description", false);
        editor.updateBlock(copy.get(1).getId(), BlockType.HERO, "{}");
        editor.moveBlockDown(copy.getFirst().getId());
        editor.deleteBlock(copy.getLast().getId());
        editor.addBlock(draft, BlockType.IMAGE, "{}");
        assertThat(editor.findPublishedBySlug("new-slug")).isEmpty();
        assertThat(editor.findPublishedBySlug("original").orElseThrow().getContentBlocks())
                .extracting(ContentBlock::getBlockType).containsOnly(BlockType.TEXT);
        var r = publisher.review(draft);
        assertThat(r.draft().getRevision()).isGreaterThanOrEqualTo(5);
        publisher.publish(draft, r.draft().getRevision(), r.live().getRevision());
        var result = editor.findPublishedBySlug("new-slug").orElseThrow();
        assertThat(result.getId()).isEqualTo(live.getId());
        assertThat(result.getTitle()).isEqualTo("Ready");
        assertThat(result.getTemplate()).isEqualTo(PageTemplate.FULL_WIDTH);
        assertThat(result.getMetaDescription()).isEqualTo("Description");
        assertThat(result.getContentBlocks()).extracting(ContentBlock::getBlockType)
                .containsExactly(BlockType.HERO, BlockType.TEXT, BlockType.IMAGE);
        assertThat(editor.findPublishedBySlug("original")).isEmpty();
    }

    @Test
    void staleReviewCannotOverwriteAChangeOnEitherSide() {
        Page live = fixture(3);
        Long draft = publisher.startDraft(live.getId());
        var before = publisher.review(draft);
        editor.moveBlockDown(before.draft().getContentBlocks().getFirst().getId());
        assertThatThrownBy(() -> publisher.publish(draft, 0, 0L)).isInstanceOf(EditorialConflict.class);
        assertThatThrownBy(() -> publisher.discard(draft, 0)).isInstanceOf(EditorialConflict.class);
        var refreshed = publisher.review(draft);
        editor.updateBlock(before.live().getContentBlocks().getFirst().getId(), BlockType.IMAGE, "{}");
        assertThatThrownBy(() -> publisher.publish(draft, refreshed.draft().getRevision(), 0L))
                .isInstanceOf(EditorialConflict.class);
        assertThat(publisher.review(draft).live().getContentBlocks().getFirst().getBlockType())
                .isEqualTo(BlockType.IMAGE);
        publisher.discard(draft, refreshed.draft().getRevision());
        assertThat(editor.getBlocksForPage(draft)).isEmpty();
        assertThat(editor.getBlocksForPage(live.getId())).hasSize(3);
    }

    @Test
    void guardsPreventAccidentalPublicationOrLoss() {
        Long id = fixture(2).getId();
        Long draft = publisher.startDraft(id);
        assertThatThrownBy(() -> editor.delete(id)).isInstanceOf(EditorialConflict.class);
        assertThatThrownBy(() -> editor.update(id, "Title", "original", PageTemplate.LANDING, null, false))
                .isInstanceOf(EditorialConflict.class);
        assertThatThrownBy(() -> editor.update(draft, "Title", "revised", PageTemplate.LANDING, null, true))
                .isInstanceOf(EditorialConflict.class);
        assertThatThrownBy(() -> publisher.startDraft(draft)).isInstanceOf(EditorialConflict.class);
        assertThatThrownBy(() -> publisher.discard(id, 0)).isInstanceOf(EditorialConflict.class);
        editor.update(draft, "Title", "revised", PageTemplate.LANDING, null, false);
        editor.create("Another", "revised", PageTemplate.DEFAULT, null, false);
        var r = publisher.review(draft);
        assertThatThrownBy(() -> publisher.publish(draft, r.draft().getRevision(), r.live().getRevision()))
                .isInstanceOf(EditorialConflict.class);
        assertThat(editor.findPublishedBySlug("original").orElseThrow().getContentBlocks()).hasSize(2);
        assertThat(pages.findById(draft)).isPresent();
    }

    @Test
    void firstPublicationKeepsTheDraftIdentity() {
        Long draft = editor.create("First", "first", PageTemplate.DEFAULT, null, false).getId();
        editor.addBlock(draft, BlockType.TEXT, "{}");
        var r = publisher.review(draft);
        assertThat(r.live()).isNull();
        assertThatThrownBy(() -> publisher.discard(draft, r.draft().getRevision())).isInstanceOf(EditorialConflict.class);
        assertThat(publisher.publish(draft, r.draft().getRevision(), null)).isEqualTo(draft);
        assertThat(editor.findPublishedBySlug("first").orElseThrow().getContentBlocks()).hasSize(1);
    }

    @Test
    void concurrentEditorsResumeOneWorkingCopy() throws Exception {
        Long id = fixture(4).getId();
        var gate = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> { gate.await(); return publisher.startDraft(id); });
            var b = pool.submit(() -> { gate.await(); return publisher.startDraft(id); });
            gate.countDown();
            assertThat(a.get(8, TimeUnit.SECONDS)).isEqualTo(b.get(8, TimeUnit.SECONDS));
        }
        assertThat(pages.count()).isEqualTo(2);
    }

    @Test
    void publicMenuUsesOneProjectionUntilTheNextCommittedChange() {
        Long id = editor.create("Home", "home", PageTemplate.DEFAULT, null, true, "Start").getId();
        Long other = editor.create("Private", "preview", PageTemplate.LANDING, null, false, "Private").getId();
        stats.clear();
        for (int i = 0; i < 50; i++) {
            assertThat(navigation.current().links()).containsExactly(new SiteNavigation.Link("home", "Start"));
        }
        assertThat(stats.getPrepareStatementCount()).isOne();
        assertThat(stats.getEntityLoadCount()).isZero();
        Long copy = publisher.startDraft(id);
        editor.update(copy, "New", "welcome", PageTemplate.LANDING, null, false, "Welcome");
        assertThat(navigation.current().home()).isEqualTo("home");
        assertThat(navigation.current().links()).containsExactly(new SiteNavigation.Link("home", "Start"));
        publisher.publish(copy, 1, 0L);
        assertThat(navigation.current().home()).isEqualTo("welcome");
        assertThat(navigation.current().links()).containsExactly(new SiteNavigation.Link("welcome", "Welcome"));
        publisher.publish(other, 0, null);
        assertThat(navigation.current().links()).hasSize(2);
        editor.update(other, "Unlisted", "preview", PageTemplate.LANDING, null, true, "");
        assertThat(navigation.current().links()).hasSize(1);
        assertThat(editor.findPublishedBySlug("preview")).isPresent();
        editor.delete(id);
        assertThat(navigation.current().links()).isEmpty();
    }

    private Page fixture(int count) {
        Page live = Page.builder().title("Original").slug("original").template(PageTemplate.DEFAULT).build();
        for (int i = count; i > 0; i--) {
            live.addBlock(ContentBlock.builder().blockType(BlockType.TEXT)
                    .content("{\"htmlContent\":\"Block " + i + "\"}").sortOrder(i * 10).build());
        }
        return pages.saveAndFlush(live);
    }
}
