package com.portfolio.cms.controller;

import com.portfolio.cms.domain.ContentBlock;
import com.portfolio.cms.domain.Page;
import com.portfolio.cms.exception.PageNotFoundException;
import com.portfolio.cms.service.PageService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequiredArgsConstructor
public class PublicPageController {

    private final PageService pageService;
    private final ObjectMapper objectMapper;

    @GetMapping("/")
    public String home() {
        return "redirect:/home";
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

        model.addAttribute("page", page);
        model.addAttribute("blocks", prepareBlocks(page.getContentBlocks()));

        return page.getTemplate().getTemplatePath();
    }

    private List<Map<String, Object>> prepareBlocks(List<ContentBlock> blocks) {
        return blocks.stream()
                .map(this::blockToMap)
                .collect(Collectors.toList());
    }

    private Map<String, Object> blockToMap(ContentBlock block) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", block.getId());
        map.put("type", block.getBlockType().name());
        map.put("sortOrder", block.getSortOrder());

        // Parse JSON content
        if (block.getContent() != null && !block.getContent().isEmpty()) {
            try {
                Map<String, Object> content = objectMapper.readValue(
                        block.getContent(),
                        new TypeReference<Map<String, Object>>() {}
                );
                map.putAll(content);
            } catch (JsonProcessingException e) {
                // If not valid JSON, just put the raw content
                map.put("content", block.getContent());
            }
        }

        return map;
    }
}
