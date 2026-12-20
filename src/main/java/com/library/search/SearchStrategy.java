package com.library.search;

import com.library.model.Book;

/** Strategy pattern: new search criteria can be added without touching BookService (Open/Closed). */
@FunctionalInterface
public interface SearchStrategy {
    boolean matches(Book book, String query);
}
