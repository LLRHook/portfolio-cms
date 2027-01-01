package com.portfolio.cms.service;

import com.portfolio.cms.repository.PageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/** Cache only public addresses and labels for this single-process site. */
@Component
@RequiredArgsConstructor
public class SiteNavigation {
    private final PageRepository pages;
    private final ApplicationEventPublisher events;
    private Menu cached;

    public record Link(String slug, String label) {}
    public record Menu(String home, List<Link> links) {}
    record Changed() {}

    public synchronized Menu current() {
        if (cached == null) {
            var items = pages.findMenuItems();
            var links = items.stream()
                    .filter(item -> item.getNavigationLabel() != null)
                    .map(item -> new Link(item.getSlug(), item.getNavigationLabel()))
                    .toList();
            String home = items.stream().anyMatch(item -> "home".equals(item.getSlug())) || links.isEmpty()
                    ? "home" : links.getFirst().slug();
            cached = new Menu(home, links);
        }
        return cached;
    }

    void changed() {
        events.publishEvent(new Changed());
    }

    // An uncommitted change must never invalidate or populate the public menu.
    @TransactionalEventListener
    synchronized void clear(Changed event) {
        cached = null;
    }
}
