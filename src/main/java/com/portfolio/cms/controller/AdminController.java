package com.portfolio.cms.controller;

import com.portfolio.cms.domain.BlockType;
import com.portfolio.cms.domain.ContentBlock;
import com.portfolio.cms.domain.Page;
import com.portfolio.cms.domain.PageTemplate;
import com.portfolio.cms.exception.EditorialConflict;
import com.portfolio.cms.exception.PageNotFoundException;
import com.portfolio.cms.service.HtmlSanitizer;
import com.portfolio.cms.service.PageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.Map;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final PageService pageService;
    private final ObjectMapper objectMapper;
    private final HtmlSanitizer htmlSanitizer;

    // Dashboard

    @GetMapping
    public String dashboard(Model model) {
        pageList(model);
        return "admin/dashboard";
    }

    // Page List

    @GetMapping("/pages")
    public String listPages(Model model) {
        pageList(model);
        return "admin/pages/list";
    }

    private void pageList(Model model) {
        var all = pageService.findAll();
        var drafts = new HashMap<Long, Page>();
        var pages = all.stream().filter(page -> page.getDraftOfId() == null).toList();
        for (Page page : all) {
            if (page.getDraftOfId() != null) drafts.put(page.getDraftOfId(), page);
        }
        model.addAttribute("pageCount", (long) pages.size());
        model.addAttribute("draftCount", drafts.size() + pages.stream().filter(p -> !p.getPublished()).count());
        model.addAttribute("pages", pages);
        model.addAttribute("drafts", drafts);
    }

    // Create Page

    @GetMapping("/pages/new")
    public String newPageForm(Model model) {
        model.addAttribute("page", Page.builder().published(false).build());
        model.addAttribute("templates", PageTemplate.values());
        model.addAttribute("isNew", true);
        return "admin/pages/form";
    }

    @PostMapping("/pages")
    public String createPage(
            @RequestParam String title,
            @RequestParam String slug,
            @RequestParam PageTemplate template,
            @RequestParam(required = false) String metaDescription,
            @RequestParam(required = false) String navigationLabel,
            @RequestParam(required = false, defaultValue = "false") Boolean published,
            RedirectAttributes redirectAttributes) {

        if (pageService.slugExists(slug)) {
            redirectAttributes.addFlashAttribute("error", "A page with this slug already exists");
            return "redirect:/admin/pages/new";
        }

        Page created = pageService.create(title, slug, template, metaDescription, published, navigationLabel);
        if (!published) {
            redirectAttributes.addFlashAttribute("success", "Draft created. Add your first block.");
            return "redirect:/admin/pages/" + created.getId() + "/blocks";
        }
        redirectAttributes.addFlashAttribute("success", "Page created successfully");
        return "redirect:/admin/pages";
    }

    // Edit Page

    @GetMapping("/pages/{id}/edit")
    public String editPageForm(@PathVariable Long id, Model model) {
        Page page = pageService.findById(id)
                .orElseThrow(() -> new PageNotFoundException(id));

        model.addAttribute("page", page);
        model.addAttribute("templates", PageTemplate.values());
        model.addAttribute("isNew", false);
        return "admin/pages/form";
    }

    @PostMapping("/pages/{id}")
    public String updatePage(
            @PathVariable Long id,
            @RequestParam String title,
            @RequestParam String slug,
            @RequestParam PageTemplate template,
            @RequestParam(required = false) String metaDescription,
            @RequestParam(required = false) String navigationLabel,
            @RequestParam(required = false, defaultValue = "false") Boolean published,
            RedirectAttributes redirectAttributes) {

        if (pageService.slugExistsForOther(slug, id)) {
            redirectAttributes.addFlashAttribute("error", "A page with this slug already exists");
            return "redirect:/admin/pages/" + id + "/edit";
        }

        Page saved = pageService.update(id, title, slug, template, metaDescription, published, navigationLabel);
        redirectAttributes.addFlashAttribute("success", saved.getPublished() ? "Page updated." : "Draft saved.");
        return saved.getPublished() ? "redirect:/admin/pages" : "redirect:/admin/pages/" + id + "/blocks";
    }

    // Delete Page

    @PostMapping("/pages/{id}/delete")
    public String deletePage(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        pageService.delete(id);
        redirectAttributes.addFlashAttribute("success", "Page deleted successfully");
        return "redirect:/admin/pages";
    }

    // Block Management

    @GetMapping("/pages/{id}/blocks")
    public String manageBlocks(@PathVariable Long id, Model model) {
        Page page = pageService.findById(id)
                .orElseThrow(() -> new PageNotFoundException(id));

        model.addAttribute("page", page);
        model.addAttribute("blocks", pageService.getBlocksForPage(id));
        model.addAttribute("blockTypes", BlockType.values());
        return "admin/pages/blocks";
    }

    // Add Block

    @PostMapping("/pages/{pageId}/blocks")
    public String addBlock(
            @PathVariable Long pageId,
            @RequestParam BlockType blockType,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String subtitle,
            @RequestParam(required = false) String backgroundImage,
            @RequestParam(required = false) String ctaText,
            @RequestParam(required = false) String ctaLink,
            @RequestParam(required = false) String htmlContent,
            @RequestParam(required = false) String imageUrl,
            @RequestParam(required = false) String altText,
            @RequestParam(required = false) String caption,
            RedirectAttributes redirectAttributes) {

        String content = buildBlockContent(blockType, title, subtitle, backgroundImage,
                ctaText, ctaLink, htmlContent, imageUrl, altText, caption);

        pageService.addBlock(pageId, blockType, content);
        redirectAttributes.addFlashAttribute("success", "Block added successfully");
        return "redirect:/admin/pages/" + pageId + "/blocks";
    }

    // Edit Block Form

    @GetMapping("/blocks/{id}/edit")
    public String editBlockForm(@PathVariable Long id, Model model) {
        ContentBlock block = pageService.findBlockById(id)
                .orElseThrow(() -> new EditorialConflict("The block no longer exists. Reload the page."));

        model.addAttribute("block", block);
        model.addAttribute("blockTypes", BlockType.values());
        model.addAttribute("pageId", block.getPage().getId());

        // Parse content for form
        if (block.getContent() != null && !block.getContent().isEmpty()) {
            try {
                Map<String, Object> content = objectMapper.readValue(
                        block.getContent(),
                        new TypeReference<Map<String, Object>>() {}
                );
                model.addAttribute("blockContent", content);
            } catch (JacksonException e) {
                model.addAttribute("blockContent", new HashMap<>());
            }
        } else {
            model.addAttribute("blockContent", new HashMap<>());
        }

        return "admin/blocks/form";
    }

    // Update Block

    @PostMapping("/blocks/{id}")
    public String updateBlock(
            @PathVariable Long id,
            @RequestParam BlockType blockType,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String subtitle,
            @RequestParam(required = false) String backgroundImage,
            @RequestParam(required = false) String ctaText,
            @RequestParam(required = false) String ctaLink,
            @RequestParam(required = false) String htmlContent,
            @RequestParam(required = false) String imageUrl,
            @RequestParam(required = false) String altText,
            @RequestParam(required = false) String caption,
            RedirectAttributes redirectAttributes) {

        ContentBlock block = pageService.findBlockById(id)
                .orElseThrow(() -> new EditorialConflict("The block no longer exists. Reload the page."));

        String content = buildBlockContent(blockType, title, subtitle, backgroundImage,
                ctaText, ctaLink, htmlContent, imageUrl, altText, caption);

        pageService.updateBlock(id, blockType, content);
        redirectAttributes.addFlashAttribute("success", "Block updated successfully");
        return "redirect:/admin/pages/" + block.getPage().getId() + "/blocks";
    }

    // Delete Block

    @PostMapping("/blocks/{id}/delete")
    public String deleteBlock(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        ContentBlock block = pageService.findBlockById(id)
                .orElseThrow(() -> new EditorialConflict("The block no longer exists. Reload the page."));
        Long pageId = block.getPage().getId();

        pageService.deleteBlock(id);
        redirectAttributes.addFlashAttribute("success", "Block deleted successfully");
        return "redirect:/admin/pages/" + pageId + "/blocks";
    }

    // Move Block Up/Down

    @PostMapping("/blocks/{id}/move-up")
    public String moveBlockUp(@PathVariable Long id) {
        Long pageId = pageService.moveBlockUp(id);
        return "redirect:/admin/pages/" + pageId + "/blocks";
    }

    @PostMapping("/blocks/{id}/move-down")
    public String moveBlockDown(@PathVariable Long id) {
        Long pageId = pageService.moveBlockDown(id);
        return "redirect:/admin/pages/" + pageId + "/blocks";
    }

    // Helper method to build JSON content

    private String buildBlockContent(BlockType blockType, String title, String subtitle,
                                     String backgroundImage, String ctaText, String ctaLink,
                                     String htmlContent, String imageUrl, String altText, String caption) {
        Map<String, Object> content = new HashMap<>();

        switch (blockType) {
            case HERO:
                if (title != null) content.put("title", title);
                if (subtitle != null) content.put("subtitle", subtitle);
                // Validate and sanitize URL
                String sanitizedBgImage = htmlSanitizer.sanitizeUrl(backgroundImage);
                if (sanitizedBgImage != null) content.put("backgroundImage", sanitizedBgImage);
                if (ctaText != null) content.put("ctaText", ctaText);
                String link = htmlSanitizer.sanitizeUrl(ctaLink);
                if (link != null) content.put("ctaLink", link);
                break;
            case TEXT:
                // Sanitize HTML content to prevent XSS
                if (htmlContent != null) content.put("htmlContent", htmlSanitizer.sanitize(htmlContent));
                break;
            case IMAGE:
                // Validate and sanitize URL
                String sanitizedImageUrl = htmlSanitizer.sanitizeUrl(imageUrl);
                if (sanitizedImageUrl != null) content.put("imageUrl", sanitizedImageUrl);
                if (altText != null) content.put("altText", altText);
                if (caption != null) content.put("caption", caption);
                break;
        }

        try {
            return objectMapper.writeValueAsString(content);
        } catch (JacksonException e) {
            return "{}";
        }
    }
}
