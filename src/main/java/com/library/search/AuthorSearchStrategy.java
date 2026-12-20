package com.library.search;

import com.library.model.Book;

public class AuthorSearchStrategy implements SearchStrategy {
    @Override
    public boolean matches(Book book, String query) {
        return book.author().toLowerCase().contains(query.trim().toLowerCase());
    }
}
