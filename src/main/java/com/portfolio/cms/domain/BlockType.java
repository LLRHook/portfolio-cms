package com.portfolio.cms.domain;

public enum BlockType {
    HERO("Hero Section"),
    TEXT("Text Content"),
    IMAGE("Image Block");

    private final String displayName;

    BlockType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
