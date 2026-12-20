package com.library.exception;

/** Raised when an entity that must be unique already exists. */
public class DuplicateEntityException extends LibraryException {
    public DuplicateEntityException(String message) {
        super(message);
    }
}
