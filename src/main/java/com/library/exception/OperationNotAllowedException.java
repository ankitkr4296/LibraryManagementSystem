package com.library.exception;

/** Raised when a request is valid but violates a business rule (limit reached, copy unavailable, ...). */
public class OperationNotAllowedException extends LibraryException {
    public OperationNotAllowedException(String message) {
        super(message);
    }
}
