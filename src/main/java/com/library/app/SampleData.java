package com.library.app;

import com.library.model.Book;
import com.library.model.Genre;
import com.library.model.Patron;
import com.library.model.PatronType;
import java.util.List;

/**
 * Hard-coded starter data so the application is usable the moment it starts.
 *
 * <p>It is deliberately isolated: it only talks to {@link LibrarySystem} through the public services, and
 * nothing else depends on it. To remove it, delete this class and the single {@code SampleData.load(...)}
 * call in {@code Main}.
 *
 * <p>What you get: branches MAIN and EAST; 8 books with copies; patrons P-0001 Alice (student),
 * P-0002 Bob (faculty), P-0003 Carol (regular); some borrowing history; and Dune (its only copy) on loan to Bob,
 * so reserving Dune as Alice and returning it as Bob shows the reservation flow immediately.
 */
public final class SampleData {
    private SampleData() { }

    public static void load(LibrarySystem lib) {
        // ----- branches -----
        lib.inventory.addBranch("MAIN", "Central Library");
        lib.inventory.addBranch("EAST", "East Branch");

        // ----- books and copies -----
        addBook(lib, "9780132350884", "Clean Code", "Robert C. Martin", 2008, Genre.TECHNOLOGY, "MAIN", 2);
        addBook(lib, "9780134685991", "Effective Java", "Joshua Bloch", 2018, Genre.TECHNOLOGY, "MAIN", 1);
        addBook(lib, "9780201633610", "Design Patterns", "Erich Gamma", 1994, Genre.TECHNOLOGY, "MAIN", 1);
        addBook(lib, "9780441013593", "Dune", "Frank Herbert", 1965, Genre.FICTION, "MAIN", 1);
        addBook(lib, "9780553293357", "Foundation", "Isaac Asimov", 1951, Genre.FICTION, "EAST", 1);
        addBook(lib, "9780547928227", "The Hobbit", "J.R.R. Tolkien", 1937, Genre.FANTASY, "EAST", 1);
        addBook(lib, "9780062316110", "Sapiens", "Yuval Noah Harari", 2011, Genre.HISTORY, "MAIN", 1);
        addBook(lib, "9780345539434", "Cosmos", "Carl Sagan", 1980, Genre.SCIENCE, "EAST", 1);

        // ----- patrons -----
        Patron alice = lib.patrons.register(PatronType.STUDENT, "Alice", "alice@example.com", "111");
        Patron bob = lib.patrons.register(PatronType.FACULTY, "Bob", "bob@example.com", "222");
        Patron carol = lib.patrons.register(PatronType.REGULAR, "Carol", "carol@example.com", "333");
        lib.patrons.setPreferredGenres(carol.getId(), List.of(Genre.FICTION, Genre.FANTASY));

        // ----- some history and current loans -----
        borrowAndReturn(lib, alice, "9780132350884", "MAIN");        // Alice: finished Clean Code
        lib.lending.checkout(alice.getId(), "9780134685991", "MAIN"); // Alice: has Effective Java now
        lib.lending.checkout(bob.getId(), "9780441013593", "MAIN");   // Bob: has the only copy of Dune
        borrowAndReturn(lib, carol, "9780553293357", "EAST");        // Carol: finished Foundation
    }

    private static void addBook(LibrarySystem lib, String isbn, String title, String author, int year,
                                Genre genre, String branchId, int copies) {
        lib.books.addBook(new Book(isbn, title, author, year, genre));
        lib.inventory.addCopies(isbn, branchId, copies);
    }

    private static void borrowAndReturn(LibrarySystem lib, Patron patron, String isbn, String branchId) {
        var loan = lib.lending.checkout(patron.getId(), isbn, branchId);
        lib.lending.returnBook(loan.getBarcode(), branchId);
    }
}
