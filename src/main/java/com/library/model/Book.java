package com.library.model;

import java.time.Year;

/**
 * Bibliographic description of a title (not a physical copy - see {@link BookItem}).
 * Immutable: an "update" replaces the record, which keeps the class free of setters.
 */
public record Book(String isbn, String title, String author, int publicationYear, Genre genre) {

    public Book {
        isbn = normalizeIsbn(isbn);
        title = requireText(title, "title");
        author = requireText(author, "author");
        if (publicationYear < 1000 || publicationYear > Year.now().getValue() + 1) {
            throw new IllegalArgumentException("Invalid publication year: " + publicationYear);
        }
        genre = genre == null ? Genre.OTHER : genre;
    }

    /** Strips spaces/hyphens, upper-cases and checks the ISBN-10 / ISBN-13 shape. */
    public static String normalizeIsbn(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("ISBN must not be null");
        }
        String s = raw.replaceAll("[\\s-]", "").toUpperCase();
        if (!s.matches("\\d{9}[\\dX]|\\d{13}")) {
            throw new IllegalArgumentException("Invalid ISBN: " + raw);
        }
        return s;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }
}
