package com.portfolio.cms.domain;

public enum PageTemplate {
    DEFAULT("Default Layout", "pages/default"),
    FULL_WIDTH("Full Width", "pages/full-width"),
    LANDING("Landing Page", "pages/landing");

    private final String displayName;
    private final String templatePath;

    PageTemplate(String displayName, String templatePath) {
        this.displayName = displayName;
        this.templatePath = templatePath;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getTemplatePath() {
        return templatePath;
    }
}
