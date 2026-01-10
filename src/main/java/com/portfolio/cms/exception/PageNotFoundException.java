package com.portfolio.cms.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class PageNotFoundException extends RuntimeException {

    public PageNotFoundException(Long id) {
        super("Page not found with id: " + id);
    }

    public PageNotFoundException(String slug) {
        super("Page not found with slug: " + slug);
    }
}
