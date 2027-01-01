package com.portfolio.cms.controller;

import com.portfolio.cms.domain.ContentBlock;
import com.portfolio.cms.domain.Page;
import com.portfolio.cms.service.PublishingService.Review;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/** Compare display positions so a move is visible without relying on block IDs. */
public record PageComparison(List<Change> changes, int unchangedBlocks) {
    public record Change(String label, String before, String after) {}

    private static final TypeReference<Map<String, Object>> FIELDS = new TypeReference<>() {};
    private static final Map<String, String> LABELS = Map.of(
            "title", "Title", "subtitle", "Subtitle", "backgroundImage", "Background",
            "ctaText", "Button", "ctaLink", "Destination", "htmlContent", "HTML",
            "imageUrl", "Image", "altText", "Alt text", "caption", "Caption");

    static PageComparison compare(Review review, ObjectMapper mapper) {
        Page draft = review.draft();
        Page live = review.live();
        var changes = new ArrayList<Change>();
        add(changes, "Title", live == null ? null : live.getTitle(), draft.getTitle());
        add(changes, "Address", live == null ? null : "/" + live.getSlug(), "/" + draft.getEditorSlug());
        add(changes, "Layout", live == null ? null : live.getTemplate().getDisplayName(),
                draft.getTemplate().getDisplayName());
        add(changes, "Menu label", live == null ? null : live.getNavigationLabel(), draft.getNavigationLabel());
        add(changes, "Description", live == null ? null : live.getMetaDescription(), draft.getMetaDescription());

        List<ContentBlock> before = live == null ? List.of() : live.getContentBlocks();
        var after = draft.getContentBlocks();
        int same = 0;
        for (int i = 0; i < Math.max(before.size(), after.size()); i++) {
            var old = i < before.size() ? before.get(i) : null;
            var next = i < after.size() ? after.get(i) : null;
            if (old != null && next != null && old.getBlockType() == next.getBlockType()
                    && Objects.equals(old.getContent(), next.getContent())) {
                same++;
                continue;
            }

            int count = changes.size();
            String label = "Block " + (i + 1);
            add(changes, label, old == null ? null : old.getBlockType().getDisplayName(),
                    next == null ? null : next.getBlockType().getDisplayName());
            var original = fields(mapper, old);
            var replacement = fields(mapper, next);
            var keys = new TreeSet<>(original.keySet());
            keys.addAll(replacement.keySet());
            for (String key : keys) {
                add(changes, label + " · " + LABELS.getOrDefault(key, key),
                        original.get(key), replacement.get(key));
            }
            if (changes.size() == count) same++;
        }
        return new PageComparison(List.copyOf(changes), same);
    }

    private static Map<String, Object> fields(ObjectMapper mapper, ContentBlock block) {
        if (block == null || block.getContent() == null) return Map.of();
        try {
            var parsed = mapper.readValue(block.getContent(), FIELDS);
            if (parsed != null) return parsed;
        } catch (JacksonException ignored) {
            // Older records may hold plain text. The comparison escapes every field.
        }
        return Map.of("Content", block.getContent());
    }

    private static void add(List<Change> changes, String label, Object from, Object to) {
        if (!Objects.equals(from, to)) {
            changes.add(new Change(label, Objects.toString(from, ""), Objects.toString(to, "")));
        }
    }
}
