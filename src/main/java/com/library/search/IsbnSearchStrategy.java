package com.library.search;

import com.library.model.Book;

/** Exact match on the normalised ISBN (hyphens and spaces in the query are ignored). */
public class IsbnSearchStrategy implements SearchStrategy {
    @Override
    public boolean matches(Book book, String query) {
        return book.isbn().equals(query.replaceAll("[\\s-]", "").toUpperCase());
    }
}
