package com.library.repository;

import com.library.model.Book;
import java.util.Collection;
import java.util.Optional;

/** Abstraction over book storage (Dependency Inversion). Swap in a DB-backed version later. */
public interface BookRepository {
    void save(Book book);
    void delete(String isbn);
    Optional<Book> findByIsbn(String isbn);
    Collection<Book> findAll();
    boolean existsByIsbn(String isbn);
}
