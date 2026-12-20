package com.library.search;

import com.library.model.Book;

public class TitleSearchStrategy implements SearchStrategy {
    @Override
    public boolean matches(Book book, String query) {
        return book.title().toLowerCase().contains(query.trim().toLowerCase());
    }
}
