package com.library.exception;

/** Raised when a book, patron, branch, copy or reservation cannot be found. */
public class NotFoundException extends LibraryException {
    public NotFoundException(String what, String id) {
        super(what + " not found: " + id);
    }
}
