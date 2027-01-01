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

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 1000})
    void versionHistoryAndRestoreStayBoundedAndRestoreIntoANewDraft(int size) {
        Page original = fixture(size);
        Long id = original.getId();
        assertThat(publisher.history(id, null).entries()).isEmpty();
        Long draft = publisher.startDraft(id);
        editor.update(draft, "Second", "new-address", PageTemplate.LANDING, "Updated", false, "New");
        editor.addBlock(draft, BlockType.TEXT, "{\"htmlContent\":\"Second edition\"}");
        publish(draft);
        Page current = editor.findPublishedBySlug("new-address").orElseThrow();
        assertThat(current.getId()).isEqualTo(id);
        assertThat(current.getContentBlocks()).hasSize(size + 1);

        stats.clear();
        var history = publisher.history(id, null);
        long list = stats.getPrepareStatementCount();
        assertThat(list).isEqualTo(3);
        assertThat(stats.getEntityLoadCount()).isEqualTo(2);
        assertThat(history.entries()).hasSize(1);
        var saved = history.entries().getFirst();
        assertThat(saved.getTitle()).isEqualTo("Original");
        assertThat(saved.getSlug()).isEqualTo("original");
        assertThat(saved.getBlockCount()).isEqualTo(size);

        stats.clear();
        var previous = publisher.compareVersion(id, saved.getId());
        assertThat(stats.getPrepareStatementCount()).isEqualTo(3);
        var copy = previous.review().draft();
        assertThat(copy.getContentBlocks()).hasSize(size);
        assertThat(previous.review().live().getTitle()).isEqualTo("Second");

        stats.clear();
        Long work = publisher.restoreDraft(id, saved.getId(), current.getRevision());
        long restore = stats.getPrepareStatementCount();
        assertThat(restore).isLessThanOrEqualTo(5);
        assertThat(stats.getEntityLoadCount()).isEqualTo(2);
        System.out.printf("HISTORY blocks=%d list=%d compare=3 restore=%d loadedOnRestore=%d%n",
                size, list, restore, stats.getEntityLoadCount());
        var restored = publisher.review(work);
        assertThat(work).isNotIn(id, draft);
        assertThat(restored.draft().getPublished()).isFalse();
        assertThat(restored.draft().getTemplate()).isEqualTo(PageTemplate.DEFAULT);
        assertThat(restored.draft().getNavigationLabel()).isNull();
        assertThat(restored.draft().getMetaDescription()).isNull();
        assertThat(restored.draft().getEditorSlug()).isEqualTo("original");
        assertThat(restored.draft().getContentBlocks()).extracting(ContentBlock::getContent)
                .containsExactlyElementsOf(copy.getContentBlocks().stream().map(ContentBlock::getContent).toList());
        assertThat(editor.findPublishedBySlug("original")).isEmpty();
        assertThat(editor.findPublishedBySlug("new-address")).isPresent();
        assertThat(publisher.history(id, null).draftId()).isEqualTo(work);
        publish(work);
        assertThat(publisher.history(id, null).entries()).extracting(v -> v.getTitle())
                .containsExactly("Second", "Original");
        assertThat(editor.findPublishedBySlug("new-address")).isEmpty();
        assertThat(editor.findPublishedBySlug("original").orElseThrow().getId()).isEqualTo(id);
    }

    @Test
    void savingAndReplacingTheSameRevisionRecordsItOnceAndNeverTouchesThePendingCopy() {
        Page live = fixture(2);
        Long id = live.getId();
        Long working = publisher.startDraft(id);
        assertThat(publisher.checkpoint(id, live.getRevision())).isTrue();
        assertThat(publisher.checkpoint(id, live.getRevision())).isFalse();
        assertThat(publisher.review(working).live().getRevision()).isEqualTo(live.getRevision());
        editor.update(working, "Next", "next", PageTemplate.LANDING, "Edited", false);
        publish(working);
        assertThat(publisher.history(id, null).entries()).hasSize(1);
        assertThat(tableCount("VersionBlock")).isEqualTo(2);
        editor.delete(id);
        assertThat(tableCount("PageVersion")).isZero();
        assertThat(tableCount("VersionBlock")).isZero();
    }

    @Test
    void aStaleOrUnrelatedVersionCanNeverReplaceADraft() {
        Page first = fixture(1);
        Long id = first.getId();
        publisher.checkpoint(id, first.getRevision());
        var version = publisher.history(id, null).entries().getFirst().getId();
        Page other = editor.create("Other", "other", PageTemplate.DEFAULT, null, true);
        assertThatThrownBy(() -> publisher.restoreDraft(other.getId(), version, other.getRevision()))
                .isInstanceOf(EditorialConflict.class);
        assertThatThrownBy(() -> publisher.compareVersion(other.getId(), version))
                .isInstanceOf(EditorialConflict.class);
        editor.addBlock(id, BlockType.TEXT, "{}");
        assertThatThrownBy(() -> publisher.restoreDraft(id, version, first.getRevision()))
                .isInstanceOf(EditorialConflict.class);
        assertThatThrownBy(() -> publisher.checkpoint(id, first.getRevision()))
                .isInstanceOf(EditorialConflict.class);
        Long working = publisher.startDraft(id);
        long today = publisher.review(working).live().getRevision();
        assertThatThrownBy(() -> publisher.restoreDraft(id, version, today))
                .isInstanceOf(EditorialConflict.class).hasMessageContaining("draft already exists");
        assertThatThrownBy(() -> publisher.history(working, null)).isInstanceOf(EditorialConflict.class);
        assertThat(publisher.review(working).draft().getContentBlocks()).hasSize(2);
        assertThat(publisher.compareVersion(id, version).review().draft().getContentBlocks()).hasSize(1);
        assertThat(publisher.history(other.getId(), null).draftId()).isNull();
    }

    @Test
    void newSavesCannotShiftTheNextHistoryPage() {
        Page live = fixture(1);
        Long id = live.getId();
        for (int i = 0; i < 14; i++) {
            editor.update(id, "Title " + i, "original", PageTemplate.DEFAULT, null, true);
            publisher.checkpoint(id, pages.findById(id).orElseThrow().getRevision());
        }
        var first = publisher.history(id, null);
        assertThat(first.entries()).hasSize(12);
        assertThat(first.entries().getFirst().getTitle()).isEqualTo("Title 13");
        assertThat(first.olderThan()).isEqualTo(first.entries().getLast().getId());
        editor.update(id, "Newer save", "original", PageTemplate.LANDING, null, true);
        publisher.checkpoint(id, pages.findById(id).orElseThrow().getRevision());
        var older = publisher.history(id, first.olderThan());
        assertThat(older.entries()).extracting(v -> v.getTitle()).containsExactly("Title 1", "Title 0");
        assertThat(older.olderThan()).isNull();
        assertThat(older.latest()).isFalse();
    }

    @Test
    void anIncompleteCopyRollsBackTheWorkingPage() {
        Page live = fixture(3);
        Long id = live.getId();
        publisher.checkpoint(id, live.getRevision());
        var version = publisher.history(id, null).entries().getFirst();
        try (var manager = factory.createEntityManager()) {
            manager.getTransaction().begin();
            manager.createNativeQuery("delete from page_version_blocks where version_id = :id and sort_order = 20")
                    .setParameter("id", version.getId()).executeUpdate();
            manager.getTransaction().commit();
        }
        assertThatThrownBy(() -> publisher.compareVersion(id, version.getId()))
                .isInstanceOf(EditorialConflict.class).hasMessageContaining("incomplete");
        assertThatThrownBy(() -> publisher.restoreDraft(id, version.getId(), live.getRevision()))
                .isInstanceOf(EditorialConflict.class).hasMessageContaining("incomplete");
        assertThat(pages.count()).isOne();
        assertThat(publisher.history(id, null).draftId()).isNull();
        assertThat(editor.findPublishedBySlug("original").orElseThrow().getContentBlocks()).hasSize(3);
    }

    @Test
    void concurrentCheckpointsAndRestoresLeaveOneSaveAndOneDraft() throws Exception {
        Page live = fixture(4);
        Long id = live.getId();
        var gate = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> { gate.await(); return publisher.checkpoint(id, live.getRevision()); });
            var b = pool.submit(() -> { gate.await(); return publisher.checkpoint(id, live.getRevision()); });
            gate.countDown();
            assertThat(a.get(8, TimeUnit.SECONDS)).isNotEqualTo(b.get(8, TimeUnit.SECONDS));
            var versions = publisher.history(id, null).entries();
            assertThat(versions).hasSize(1);
            editor.update(id, "Now", "current", PageTemplate.DEFAULT, null, true);
            long revision = pages.findById(id).orElseThrow().getRevision();
            var copy = new CountDownLatch(1);
            java.util.concurrent.Callable<Boolean> restore = () -> {
                copy.await();
                try {
                    publisher.restoreDraft(id, versions.getFirst().getId(), revision);
                    return true;
                } catch (EditorialConflict occupied) {
                    assertThat(occupied.getMessage()).contains("draft already exists");
                    return false;
                }
            };
            var first = pool.submit(restore);
            var second = pool.submit(restore);
            copy.countDown();
            assertThat(first.get(8, TimeUnit.SECONDS)).isNotEqualTo(second.get(8, TimeUnit.SECONDS));
        }
        var history = publisher.history(id, null);
        assertThat(history.live().getTitle()).isEqualTo("Now");
        assertThat(publisher.review(history.draftId()).draft().getTitle()).isEqualTo("Original");
        assertThat(tableCount("VersionBlock")).isEqualTo(4);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 10, 1000})
    void deleteOnePageWithHistoryWithoutTouchingOtherPages(int blocks) {
        Page live = fixture(blocks);
        Page other = editor.create("Other", "other", PageTemplate.DEFAULT, null, true);
        editor.addBlock(other.getId(), BlockType.TEXT, "{}");
        publisher.checkpoint(live.getId(), live.getRevision());
        publisher.checkpoint(other.getId(), pages.findById(other.getId()).orElseThrow().getRevision());
        stats.clear();
        editor.delete(live.getId());
        long statements = stats.getPrepareStatementCount();
        long entities = stats.getEntityLoadCount();
        System.out.printf("REMOVE blocks=%d statements=%d loaded=%d%n", blocks, statements, entities);
        assertThat(statements).isEqualTo(4);
        assertThat(entities).isOne();
        assertThat(tableCount("PageVersion")).isOne();
        assertThat(tableCount("VersionBlock")).isOne();
        assertThat(tableCount("ContentBlock")).isOne();
        assertThat(pages.count()).isOne();
        assertThat(publisher.history(other.getId(), null).entries().getFirst().getTitle()).isEqualTo("Other");
    }

    private long tableCount(String entity) {
        try (var manager = factory.createEntityManager()) {
            return manager.createQuery("select count(r) from " + entity + " r", Long.class).getSingleResult();
        }
    }

    private void publish(Long draft) {
        var review = publisher.review(draft);
        publisher.publish(draft, review.draft().getRevision(), review.live().getRevision());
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
