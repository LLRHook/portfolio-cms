package com.portfolio.cms.controller;

import com.portfolio.cms.domain.ContentBlock;
import com.portfolio.cms.domain.Page;
import com.portfolio.cms.exception.PageNotFoundException;
import com.portfolio.cms.service.PageService;
import com.portfolio.cms.service.SiteNavigation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
public class PublicPageController {

    private static final TypeReference<Map<String, Object>> BLOCK_CONTENT = new TypeReference<>() {};

    private final PageService pageService;
    private final ObjectMapper objectMapper;
    private final SiteNavigation navigation;

    @GetMapping("/")
    public String home() {
        return "redirect:/" + navigation.current().home();
    }

    @GetMapping("/{slug}")
    public String viewPage(@PathVariable String slug, Model model) {
        // Don't intercept admin or auth routes
        if (slug.equals("admin")) {
            return "forward:/admin";
        }
        if (slug.equals("login") || slug.equals("logout")) {
            return "forward:/" + slug;
        }

        Page page = pageService.findPublishedBySlug(slug)
                .orElseThrow(() -> new PageNotFoundException(slug));

        return render(page, model);
    }

    @GetMapping("/admin/pages/{id}/preview")
    public String preview(@PathVariable Long id, Model model) {
        model.addAttribute("preview", true);
        return render(pageService.preview(id), model);
    }

    private String render(Page page, Model model) {
        model.addAttribute("page", page);
        model.addAttribute("menu", navigation.current().links());
        model.addAttribute("blocks", prepareBlocks(page.getContentBlocks()));

        return page.getTemplate().getTemplatePath();
    }

    private List<Map<String, Object>> prepareBlocks(List<ContentBlock> blocks) {
        return blocks.stream()
                .map(this::blockToMap)
                .toList();
    }

    private Map<String, Object> blockToMap(ContentBlock block) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", block.getId());
        map.put("type", block.getBlockType().name());
        map.put("sortOrder", block.getSortOrder());

        // Parse JSON content
        if (block.getContent() != null && !block.getContent().isEmpty()) {
            try {
                var content = objectMapper.readValue(block.getContent(), BLOCK_CONTENT);
                if (content != null) {
                    map.putAll(content);
                }
            } catch (JacksonException e) {
                // If not valid JSON, just put the raw content
                map.put("content", block.getContent());
            }
        }

        return map;
    }
}
