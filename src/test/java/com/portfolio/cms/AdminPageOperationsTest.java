package com.portfolio.cms;

import com.portfolio.cms.controller.AdminController;
import com.portfolio.cms.domain.BlockType;
import com.portfolio.cms.domain.PageTemplate;
import com.portfolio.cms.repository.PageRepository;
import com.portfolio.cms.service.HtmlSanitizer;
import com.portfolio.cms.service.PageService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = PageOperationsTest.Config.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
            "spring.datasource.url=jdbc:h2:mem:page_operations",
            "spring.jpa.properties.hibernate.generate_statistics=true",
            "spring.jpa.open-in-view=false"
        })
class AdminPageOperationsTest {

    @Autowired PageRepository pages;
    @Autowired PageService service;
    @Autowired ObjectMapper mapper;
    @Autowired EntityManagerFactory factory;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        pages.deleteAll();
        var controller = new AdminController(service, mapper, mock(HtmlSanitizer.class));
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void dashboardCountsTheRowsItAlreadyLoaded() throws Exception {
        service.create("Published", "published", PageTemplate.DEFAULT, null, true);
        service.create("Draft", "draft", PageTemplate.DEFAULT, null, false);
        var stats = factory.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        mvc.perform(get("/admin"))
                .andExpect(view().name("admin/dashboard"))
                .andExpect(model().attribute("pageCount", 2L));
        System.out.printf("GET /admin statements=%d%n", stats.getPrepareStatementCount());
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1L);
    }

    @Test
    void blockActionsReturnToTheirOwningPageWithoutAnOpenSession() throws Exception {
        var id = service.create("Draft", "draft", PageTemplate.DEFAULT, null, false).getId();
        var first = service.addBlock(id, BlockType.HERO, "{\"title\":\"Sample\"}");
        service.addBlock(id, BlockType.TEXT, "{}");
        String url = "/admin/blocks/" + first.getId();
        String blocks = "/admin/pages/" + id + "/blocks";

        mvc.perform(get(url + "/edit"))
                .andExpect(model().attribute("pageId", id))
                .andExpect(model().attribute("blockContent", java.util.Map.of("title", "Sample")));
        mvc.perform(post(url + "/move-down")).andExpect(redirectedUrl(blocks));
        assertThat(service.getBlocksForPage(id).getLast().getId()).isEqualTo(first.getId());
        mvc.perform(post(url + "/move-up")).andExpect(redirectedUrl(blocks));
        assertThat(service.getBlocksForPage(id).getFirst().getId()).isEqualTo(first.getId());
        mvc.perform(post(url + "/delete")).andExpect(redirectedUrl(blocks));
        assertThat(service.getBlocksForPage(id)).hasSize(1);
    }
}
