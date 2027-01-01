package com.portfolio.cms.controller;

import com.portfolio.cms.service.PublishingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tools.jackson.databind.ObjectMapper;

@Controller
@RequestMapping("/admin/pages")
@RequiredArgsConstructor
public class PublishingController {
    private final PublishingService publishing;
    private final ObjectMapper mapper;

    @PostMapping("/{id}/draft")
    public String start(@PathVariable Long id) {
        return "redirect:/admin/pages/" + publishing.startDraft(id) + "/blocks";
    }

    @GetMapping("/{id}/review")
    public String review(@PathVariable Long id, Model model) {
        var review = publishing.review(id);
        model.addAttribute("draft", review.draft());
        model.addAttribute("live", review.live());
        model.addAttribute("comparison", PageComparison.compare(review, mapper));
        return "admin/pages/review";
    }

    @GetMapping("/{id}/history")
    public String history(@PathVariable Long id, @RequestParam(required = false) Long before, Model model) {
        model.addAttribute("history", publishing.history(id, before));
        return "admin/pages/history";
    }

    @PostMapping("/{id}/history")
    public String checkpoint(@PathVariable Long id, @RequestParam long liveRevision,
                             RedirectAttributes messages) {
        boolean saved = publishing.checkpoint(id, liveRevision);
        messages.addFlashAttribute("success", saved ? "Current version saved." : "This version is already saved.");
        return "redirect:/admin/pages/" + id + "/history";
    }

    @GetMapping("/{id}/history/{versionId}")
    public String version(@PathVariable Long id, @PathVariable Long versionId, Model model) {
        var past = publishing.compareVersion(id, versionId);
        model.addAttribute("live", past.review().live());
        model.addAttribute("version", past.version());
        model.addAttribute("draftId", past.draftId());
        model.addAttribute("comparison", PageComparison.compare(past.review(), mapper));
        return "admin/pages/version";
    }

    @PostMapping("/{id}/history/{versionId}/restore")
    public String restore(@PathVariable Long id, @PathVariable Long versionId,
                          @RequestParam long liveRevision, RedirectAttributes messages) {
        Long draft = publishing.restoreDraft(id, versionId, liveRevision);
        messages.addFlashAttribute("success", "Version copied to a private draft. The live page is unchanged.");
        return "redirect:/admin/pages/" + draft + "/review";
    }

    @PostMapping("/{id}/publish")
    public String publish(@PathVariable Long id, @RequestParam long draftRevision,
                          @RequestParam(required = false) Long liveRevision, RedirectAttributes messages) {
        publishing.publish(id, draftRevision, liveRevision);
        messages.addFlashAttribute("success", "Page published.");
        return "redirect:/admin/pages";
    }

    @PostMapping("/{id}/discard")
    public String discard(@PathVariable Long id, @RequestParam long draftRevision, RedirectAttributes messages) {
        publishing.discard(id, draftRevision);
        messages.addFlashAttribute("success", "Draft discarded. The published page is unchanged.");
        return "redirect:/admin/pages";
    }
}
