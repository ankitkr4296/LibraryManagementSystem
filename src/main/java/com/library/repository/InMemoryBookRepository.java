package com.library.repository;

import com.library.model.Book;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class InMemoryBookRepository implements BookRepository {
    private final Map<String, Book> books = new LinkedHashMap<>();

    @Override public void save(Book book) { books.put(book.isbn(), book); }
    @Override public void delete(String isbn) { books.remove(isbn); }
    @Override public Optional<Book> findByIsbn(String isbn) { return Optional.ofNullable(books.get(isbn)); }
    @Override public Collection<Book> findAll() { return Collections.unmodifiableCollection(books.values()); }
    @Override public boolean existsByIsbn(String isbn) { return books.containsKey(isbn); }
}
