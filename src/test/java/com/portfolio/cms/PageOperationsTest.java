package com.portfolio.cms;

import com.portfolio.cms.controller.PublicPageController;
import com.portfolio.cms.domain.BlockType;
import com.portfolio.cms.domain.ContentBlock;
import com.portfolio.cms.domain.Page;
import com.portfolio.cms.domain.PageTemplate;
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
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = PageOperationsTest.Config.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
            "spring.datasource.url=jdbc:h2:mem:page_operations",
            "spring.jpa.properties.hibernate.generate_statistics=true",
            "spring.jpa.open-in-view=false"
        })
class PageOperationsTest {

    @Configuration
    @EnableAutoConfiguration
    @Import({PageService.class, PublicPageController.class, PublishingService.class, SiteNavigation.class})
    static class Config {}

    @Autowired PageRepository pages;
    @Autowired SiteNavigation navigation;
    @Autowired PageService service;
    @Autowired PublicPageController controller;
    @Autowired EntityManagerFactory factory;

    private MockMvc mvc;
    private Statistics stats;

    @BeforeEach
    void setUp() {
        pages.deleteAll();
        stats = factory.unwrap(SessionFactory.class).getStatistics();
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 4, 100})
    void publishedPageLoadsOrderedBlocksInOneStatement(int size) throws Exception {
        fixture("sample", size);
        navigation.current(); // Warm the separate navigation projection.
        stats.clear();
        var result = mvc.perform(get("/sample"))
                .andExpect(status().isOk())
                .andExpect(view().name("pages/landing"))
                .andReturn().getModelAndView();

        var blocks = (List<?>) result.getModel().get("blocks");
        assertThat(blocks).hasSize(size);
        for (int i = 0; i < size; i++) {
            var block = (Map<?, ?>) blocks.get(i);
            assertThat(block.get("sortOrder")).isEqualTo((i + 1) * 10);
            assertThat(block.get("type")).isEqualTo("TEXT");
            assertThat(block.get("htmlContent")).isEqualTo("Sample " + (i + 1));
        }
        System.out.printf("GET /sample blocks=%d statements=%d%n", size, stats.getPrepareStatementCount());
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1L); // public read
    }

    @Test
    void rootRedirectsAndDraftsAndMissingPagesStayPrivate() throws Exception {
        var draft = service.create("Draft", "draft", PageTemplate.DEFAULT, null, false);
        service.addBlock(draft.getId(), BlockType.TEXT, "{}");
        mvc.perform(get("/")).andExpect(redirectedUrl("/home"));
        mvc.perform(get("/draft")).andExpect(status().isNotFound());
        mvc.perform(get("/missing")).andExpect(status().isNotFound());
    }

    @Test
    void publicReadsReflectEditsAndUnpublishingImmediately() throws Exception {
        var page = fixture("sample", 1);
        var blockId = page.getContentBlocks().getFirst().getId();
        mvc.perform(get("/sample")).andExpect(status().isOk());

        service.updateBlock(blockId, BlockType.HERO, "{\"title\":\"Updated\"}");
        var result = mvc.perform(get("/sample")).andExpect(status().isOk()).andReturn().getModelAndView();
        var block = (Map<?, ?>) ((List<?>) result.getModel().get("blocks")).getFirst();
        assertThat(block.get("type")).isEqualTo("HERO");
        assertThat(block.get("title")).isEqualTo("Updated");

        service.update(page.getId(), "Sample", "sample", PageTemplate.LANDING, null, false);
        mvc.perform(get("/sample")).andExpect(status().isNotFound());
    }

    @Test
    void malformedJsonPreservesTheRawBlockFallback() throws Exception {
        var page = fixture("legacy", 0);
        service.addBlock(page.getId(), BlockType.TEXT, "invalid json");
        var result = mvc.perform(get("/legacy")).andExpect(status().isOk()).andReturn().getModelAndView();
        var block = (Map<?, ?>) ((List<?>) result.getModel().get("blocks")).getFirst();
        assertThat(block.get("content")).isEqualTo("invalid json");
    }

    @ParameterizedTest
    @ValueSource(ints = {4, 100})
    void reorderLoadsOnlyTheSelectedBlockAndItsNeighbor(int size) {
        var page = fixture("sample", size);
        var selected = page.getContentBlocks().get(1);
        var neighbor = page.getContentBlocks().getFirst();
        stats.clear();
        service.moveBlockDown(selected.getId());
        System.out.printf("move down blocks=%d entities=%d updates=%d%n",
                size, stats.getEntityLoadCount(), stats.getEntityUpdateCount());
        assertThat(stats.getEntityLoadCount()).isEqualTo(2L); // move loads
        assertThat(stats.getEntityUpdateCount()).isEqualTo(2);
        assertThat(service.getBlocksForPage(page.getId())).extracting(ContentBlock::getId)
                .endsWith(neighbor.getId(), selected.getId());
    }

    @Test
    void movesRespectPageBoundariesGapsAndFirstAndLastPositions() {
        var page = fixture("sample", 3);
        var other = fixture("other", 4);
        var first = page.getContentBlocks().getLast().getId();
        var middle = page.getContentBlocks().get(1).getId();
        var last = page.getContentBlocks().getFirst().getId();

        stats.clear();
        service.moveBlockUp(first);
        service.moveBlockDown(last);
        assertThat(stats.getEntityUpdateCount()).isZero();
        service.moveBlockUp(last);
        assertThat(service.getBlocksForPage(page.getId())).extracting(ContentBlock::getId)
                .containsExactly(first, last, middle);
        assertThat(service.getBlocksForPage(other.getId())).extracting(ContentBlock::getSortOrder)
                .containsExactly(10, 20, 30, 40);
    }

    // Insert in reverse order with gaps, as after edits and deletions.
    private Page fixture(String slug, int size) {
        var page = Page.builder().slug(slug).title("Sample").template(PageTemplate.LANDING).build();
        for (int i = size; i > 0; i--) {
            page.addBlock(ContentBlock.builder().blockType(BlockType.TEXT).sortOrder(i * 10)
                    .content("{\"htmlContent\":\"Sample " + i + "\"}").build());
        }
        return pages.saveAndFlush(page);
    }
}
