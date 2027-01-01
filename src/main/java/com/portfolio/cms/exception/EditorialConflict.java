package com.portfolio.cms.exception;

/** The database no longer matches the editor's review or proposed action. */
public class EditorialConflict extends RuntimeException {
    public EditorialConflict(String message) {
        super(message);
    }
}
