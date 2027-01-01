package com.portfolio.cms.service;

import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.springframework.stereotype.Service;

@Service
public class HtmlSanitizer {

    private final PolicyFactory policy;

    public HtmlSanitizer() {
        this.policy = new HtmlPolicyBuilder()
                // Allow basic text formatting
                .allowElements("p", "br", "strong", "b", "em", "i", "u", "s", "strike")
                // Allow headings
                .allowElements("h1", "h2", "h3", "h4", "h5", "h6")
                // Allow lists
                .allowElements("ul", "ol", "li")
                // Allow links with href (http/https only)
                .allowElements("a")
                .allowUrlProtocols("http", "https")
                .allowAttributes("href").onElements("a")
                .allowAttributes("target").matching(false, "_blank").onElements("a")
                .requireRelNofollowOnLinks()
                // Allow blockquote and code
                .allowElements("blockquote", "code", "pre")
                // Allow div and span for basic structure
                .allowElements("div", "span")
                // Allow class attribute for styling
                .allowAttributes("class").globally()
                .toFactory();
    }

    public String sanitize(String html) {
        if (html == null || html.isEmpty()) {
            return html;
        }
        return policy.sanitize(html);
    }

    public boolean isValidUrl(String url) {
        if (url == null || url.isEmpty()) {
            return true;
        }
        // Allow relative URLs
        if (url.startsWith("/")) {
            return true;
        }
        // Allow http and https URLs only
        return url.startsWith("http://") || url.startsWith("https://");
    }

    public String sanitizeUrl(String url) {
        if (url == null || url.isBlank() || !isValidUrl(url)) {
            return null;
        }
        return url;
    }
}
