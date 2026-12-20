package com.library.service;

import com.library.exception.DuplicateEntityException;
import com.library.exception.NotFoundException;
import com.library.exception.OperationNotAllowedException;
import com.library.model.Book;
import com.library.model.BookItem;
import com.library.model.BookStatus;
import com.library.repository.BookRepository;
import com.library.search.AuthorSearchStrategy;
import com.library.search.IsbnSearchStrategy;
import com.library.search.SearchStrategy;
import com.library.search.TitleSearchStrategy;
import java.util.Collection;
import java.util.List;
import java.util.logging.Logger;

/** Catalogue management: add / update / remove / search books. */
public class BookService {
    private static final Logger LOG = Logger.getLogger(BookService.class.getName());

    private final BookRepository books;
    private final InventoryService inventory;

    public BookService(BookRepository books, InventoryService inventory) {
        this.books = books;
        this.inventory = inventory;
    }

    public Book addBook(Book book) {
        if (books.existsByIsbn(book.isbn())) {
            throw new DuplicateEntityException("Book already exists: " + book.isbn());
        }
        books.save(book);
        LOG.info("Book added: " + book);
        return book;
    }

    /** Replaces the details of an existing title (the ISBN identifies it and cannot change). */
    public Book updateBook(Book updated) {
        getBook(updated.isbn());
        books.save(updated);
        LOG.info("Book updated: " + updated);
        return updated;
    }

    /** Removes a title and its shelf copies; refused while any copy is out, on hold or in transit. */
    public void removeBook(String isbn) {
        String key = Book.normalizeIsbn(isbn);
        getBook(key);
        List<BookItem> copies = inventory.copiesOf(key);
        if (copies.stream().anyMatch(c -> c.status() != BookStatus.AVAILABLE)) {
            throw new OperationNotAllowedException("Cannot remove " + key + ": some copies are not on the shelf");
        }
        copies.forEach(c -> inventory.removeCopy(c.barcode()));
        books.delete(key);
        LOG.info("Book removed: " + key);
    }

    public Book getBook(String isbn) {
        String key = Book.normalizeIsbn(isbn);
        return books.findByIsbn(key).orElseThrow(() -> new NotFoundException("Book", key));
    }

    public Collection<Book> findAll() {
        return books.findAll();
    }

    public List<Book> search(SearchStrategy strategy, String query) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        return books.findAll().stream().filter(b -> strategy.matches(b, query)).toList();
    }

    public List<Book> searchByTitle(String query) { return search(new TitleSearchStrategy(), query); }
    public List<Book> searchByAuthor(String query) { return search(new AuthorSearchStrategy(), query); }
    public List<Book> searchByIsbn(String query) { return search(new IsbnSearchStrategy(), query); }
}
