package com.library;

import com.library.app.LibrarySystem;
import com.library.exception.DuplicateEntityException;
import com.library.exception.LibraryException;
import com.library.exception.NotFoundException;
import com.library.exception.OperationNotAllowedException;
import com.library.model.Book;
import com.library.model.BookItem;
import com.library.model.BookStatus;
import com.library.model.Genre;
import com.library.model.LoanRecord;
import com.library.model.Patron;
import com.library.model.PatronType;
import com.library.model.Reservation;
import com.library.recommendation.Recommendation;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Dependency-free test runner (no JUnit download needed). Exits non-zero on any failure.
 * Run: java -cp out com.library.LibraryTests
 */
public class LibraryTests {
    static final String A = "9780132350884", B = "9780134685991", C = "9780441013593",
            D = "9780553293357", E = "9780547928227";

    /** Clock the tests can move forward. */
    static class TestClock extends Clock {
        Instant now = Instant.parse("2026-01-01T10:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void plusDays(int d) { now = now.plusSeconds(86400L * d); }
    }

    static int passed, failed;
    static List<String> notifications;
    static TestClock clock;

    static LibrarySystem newLibrary() {
        notifications = new ArrayList<>();
        clock = new TestClock();
        LibrarySystem lib = LibrarySystem.create(clock, (p, msg) -> notifications.add(p.getId() + ": " + msg));
        lib.inventory.addBranch("MAIN", "Main");
        lib.inventory.addBranch("EAST", "East");
        lib.books.addBook(new Book(A, "Clean Code", "Robert Martin", 2008, Genre.TECHNOLOGY));
        lib.books.addBook(new Book(B, "Effective Java", "Joshua Bloch", 2018, Genre.TECHNOLOGY));
        lib.books.addBook(new Book(C, "Dune", "Frank Herbert", 1965, Genre.FICTION));
        lib.books.addBook(new Book(D, "Foundation", "Isaac Asimov", 1951, Genre.FICTION));
        lib.books.addBook(new Book(E, "The Hobbit", "J.R.R. Tolkien", 1937, Genre.FANTASY));
        return lib;
    }

    public static void main(String[] args) {
        Logger.getLogger("").setLevel(Level.OFF);
        test("book add/update/search/remove", () -> {
            LibrarySystem lib = newLibrary();
            check(lib.books.searchByTitle("clean").size() == 1, "title search");
            check(lib.books.searchByAuthor("BLOCH").size() == 1, "author search is case-insensitive");
            check(lib.books.searchByIsbn("978-0-44101-359-3").get(0).title().equals("Dune"), "isbn search ignores hyphens");
            lib.books.updateBook(new Book(A, "Clean Code 2", "Robert Martin", 2008, Genre.TECHNOLOGY));
            check(lib.books.getBook(A).title().equals("Clean Code 2"), "update");
            lib.books.removeBook(A);
            expect(NotFoundException.class, () -> lib.books.getBook(A));
            expect(DuplicateEntityException.class,
                    () -> lib.books.addBook(new Book(B, "x", "y", 2000, Genre.OTHER)));
            expect(IllegalArgumentException.class, () -> new Book("123", "t", "a", 2000, Genre.OTHER));
        });
        test("patron registration, update and validation", () -> {
            LibrarySystem lib = newLibrary();
            Patron p = lib.patrons.register(PatronType.STUDENT, "Ann", "ann@x.com", "1");
            lib.patrons.updateContact(p.getId(), "Ann B", "annb@x.com", "2");
            check(lib.patrons.getPatron(p.getId()).getName().equals("Ann B"), "update name");
            expect(DuplicateEntityException.class,
                    () -> lib.patrons.register(PatronType.REGULAR, "Z", "annb@x.com", ""));
            expect(IllegalArgumentException.class,
                    () -> lib.patrons.register(PatronType.REGULAR, "Z", "not-an-email", ""));
            check(p.maxActiveLoans() == 5 && p.loanPeriodDays() == 21, "student rules");
        });
        test("checkout, return, history and inventory counts", () -> {
            LibrarySystem lib = newLibrary();
            lib.inventory.addCopies(A, "MAIN", 2);
            Patron p = lib.patrons.register(PatronType.REGULAR, "Ann", "ann@x.com", "");
            LoanRecord loan = lib.lending.checkout(p.getId(), A, "MAIN");
            check(lib.inventory.summary(null).borrowed() == 1 && lib.inventory.summary(null).available() == 1, "counts after checkout");
            check(p.getActiveLoans().size() == 1, "active loans");
            expect(OperationNotAllowedException.class, () -> lib.lending.checkout(p.getId(), A, "MAIN")); // same title twice
            lib.lending.returnBook(loan.getBarcode(), "MAIN");
            check(lib.inventory.summary(null).available() == 2, "counts after return");
            check(p.getBorrowingHistory().size() == 1 && !p.getBorrowingHistory().get(0).isActive(), "history kept");
            expect(OperationNotAllowedException.class, () -> lib.lending.returnBook(loan.getBarcode(), "MAIN"));
        });
        test("loan limit by patron type and overdue detection", () -> {
            LibrarySystem lib = newLibrary();
            for (String isbn : List.of(A, B, C, D)) lib.inventory.addCopies(isbn, "MAIN", 1);
            Patron p = lib.patrons.register(PatronType.REGULAR, "Ann", "ann@x.com", ""); // limit 3
            lib.lending.checkout(p.getId(), A, "MAIN");
            lib.lending.checkout(p.getId(), B, "MAIN");
            lib.lending.checkout(p.getId(), C, "MAIN");
            expect(OperationNotAllowedException.class, () -> lib.lending.checkout(p.getId(), D, "MAIN"));
            check(lib.lending.overdueLoans().isEmpty(), "not overdue yet");
            clock.plusDays(15);
            check(lib.lending.overdueLoans().size() == 3, "overdue after 14 days");
        });
        test("cannot remove a book while a copy is borrowed", () -> {
            LibrarySystem lib = newLibrary();
            lib.inventory.addCopies(A, "MAIN", 1);
            Patron p = lib.patrons.register(PatronType.REGULAR, "Ann", "ann@x.com", "");
            lib.lending.checkout(p.getId(), A, "MAIN");
            expect(OperationNotAllowedException.class, () -> lib.books.removeBook(A));
            expect(OperationNotAllowedException.class, () -> lib.patrons.removePatron(p.getId()));
        });
        test("reservation queue, hold and notification (FIFO)", () -> {
            LibrarySystem lib = newLibrary();
            lib.inventory.addCopies(C, "MAIN", 1);
            Patron a = lib.patrons.register(PatronType.REGULAR, "A", "a@x.com", "");
            Patron b = lib.patrons.register(PatronType.REGULAR, "B", "b@x.com", "");
            Patron c = lib.patrons.register(PatronType.REGULAR, "C", "c@x.com", "");
            expect(OperationNotAllowedException.class, () -> lib.reservations.reserve(a.getId(), C)); // available
            LoanRecord loan = lib.lending.checkout(a.getId(), C, "MAIN");
            Reservation rb = lib.reservations.reserve(b.getId(), C);
            Reservation rc = lib.reservations.reserve(c.getId(), C);
            expect(DuplicateEntityException.class, () -> lib.reservations.reserve(b.getId(), C));
            lib.lending.returnBook(loan.getBarcode(), "MAIN");
            check(notifications.size() == 1 && notifications.get(0).startsWith(b.getId()), "only first in queue notified");
            check(lib.inventory.getItem(loan.getBarcode()).status() == BookStatus.ON_HOLD, "copy on hold");
            expect(OperationNotAllowedException.class, () -> lib.lending.checkout(c.getId(), C, "MAIN")); // held for B
            lib.lending.checkout(b.getId(), C, "MAIN");
            check(rb.getStatus() == Reservation.Status.FULFILLED, "B fulfilled");
            check(rc.getStatus() == Reservation.Status.WAITING && lib.reservations.queueLength(C) == 1, "C still waiting");
        });
        test("cancelling a ready reservation passes the copy to the next patron", () -> {
            LibrarySystem lib = newLibrary();
            lib.inventory.addCopies(C, "MAIN", 1);
            Patron a = lib.patrons.register(PatronType.REGULAR, "A", "a@x.com", "");
            Patron b = lib.patrons.register(PatronType.REGULAR, "B", "b@x.com", "");
            Patron c = lib.patrons.register(PatronType.REGULAR, "C", "c@x.com", "");
            LoanRecord loan = lib.lending.checkout(a.getId(), C, "MAIN");
            Reservation rb = lib.reservations.reserve(b.getId(), C);
            lib.reservations.reserve(c.getId(), C);
            lib.lending.returnBook(loan.getBarcode(), "MAIN");
            lib.reservations.cancel(rb.getId());
            check(notifications.size() == 2 && notifications.get(1).startsWith(c.getId()), "C notified after B cancels");
        });
        test("branch transfer and reservation pickup on arrival", () -> {
            LibrarySystem lib = newLibrary();
            BookItem copy = lib.inventory.addCopies(A, "MAIN", 1).get(0);
            lib.transfers.initiate(copy.barcode(), "EAST");
            check(copy.status() == BookStatus.IN_TRANSIT, "in transit");
            Patron p = lib.patrons.register(PatronType.REGULAR, "A", "a@x.com", "");
            expect(OperationNotAllowedException.class, () -> lib.lending.checkout(p.getId(), A, "MAIN"));
            Reservation r = lib.reservations.reserve(p.getId(), A); // nothing on shelf anywhere
            lib.transfers.complete(copy.barcode());
            check(copy.branchId().equals("EAST") && copy.status() == BookStatus.ON_HOLD, "arrived and held");
            check(r.getStatus() == Reservation.Status.READY && notifications.size() == 1, "patron notified");
            expect(OperationNotAllowedException.class, () -> lib.transfers.initiate(copy.barcode(), "MAIN")); // on hold
        });
        test("return at another branch moves the copy", () -> {
            LibrarySystem lib = newLibrary();
            lib.inventory.addCopies(A, "MAIN", 1);
            Patron p = lib.patrons.register(PatronType.REGULAR, "A", "a@x.com", "");
            LoanRecord loan = lib.lending.checkout(p.getId(), A, "MAIN");
            lib.lending.returnBook(loan.getBarcode(), "EAST");
            check(lib.inventory.getItem(loan.getBarcode()).branchId().equals("EAST"), "copy now at EAST");
            check(lib.inventory.summary("EAST").available() == 1 && lib.inventory.summary("MAIN").total() == 0, "per-branch summary");
        });
        test("recommendations combine genre affinity and collaborative filtering", () -> {
            LibrarySystem lib = newLibrary();
            for (String isbn : List.of(A, B, C, D, E)) lib.inventory.addCopies(isbn, "MAIN", 2);
            Patron me = lib.patrons.register(PatronType.FACULTY, "Me", "me@x.com", "");
            Patron twin = lib.patrons.register(PatronType.FACULTY, "Twin", "twin@x.com", "");
            Patron other = lib.patrons.register(PatronType.FACULTY, "Other", "other@x.com", "");
            read(lib, me, C);                // I read Dune (fiction)
            read(lib, twin, C); read(lib, twin, E); // twin read Dune + Hobbit
            read(lib, other, A);             // unrelated reader
            List<Recommendation> recs = lib.recommendations.recommend(me.getId(), 3);
            check(!recs.isEmpty() && recs.get(0).book().isbn().equals(E), "Hobbit ranked first (twin overlap)");
            check(recs.stream().noneMatch(r -> r.book().isbn().equals(C)), "already-read book excluded");
            check(recs.size() <= 3, "limit respected");
            check(recs.stream().anyMatch(r -> r.book().isbn().equals(D)), "same-genre book also suggested");
            lib.patrons.setPreferredGenres(me.getId(), List.of(Genre.TECHNOLOGY));
            check(lib.recommendations.recommend(me.getId(), 5).stream().anyMatch(r -> r.book().genre() == Genre.TECHNOLOGY),
                    "preferences influence results");
        });

        test("console app: scripted input drives the services and survives bad input", () -> {
            String script = String.join("\n",
                    "3", "1", "P-0001", "9780345539434", "EAST", "0",  // lending > checkout Cosmos
                    "1", "4", "1", "dune", "0",            // books > search by title
                    "banana", "99",                        // invalid menu input
                    "3", "1", "P-9999", "9780345539434", "EAST", "0",  // unknown patron -> error, not crash
                    "5", "1", "P-0002", "9780345539434", "0",          // reservations > reserve Cosmos
                    "0") + "\n";
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
            LibrarySystem lib = LibrarySystem.create(clock = new TestClock(), (p, m) -> { });
            com.library.app.SampleData.load(lib);
            new com.library.app.ConsoleApp(lib, new java.io.ByteArrayInputStream(script.getBytes()),
                    new java.io.PrintStream(buf, true)).run();
            String o = buf.toString();
            check(o.contains("Checked out (Cosmos)"), "checkout through the menu");
            check(o.contains("9780441013593 | Dune"), "search result shown");
            check(o.contains("Please enter a number from the menu."), "bad menu input handled");
            check(o.contains("! Patron not found: P-9999"), "domain error shown, app continues");
            check(o.contains("Reserved."), "reservation through the menu");
            check(o.contains("Goodbye!"), "clean exit");
        });
        test("default data: loads, is consistent and supports the reservation flow", () -> {
            LibrarySystem lib = LibrarySystem.create(new TestClock(), (p, m) -> notifications.add(m));
            notifications = new ArrayList<>();
            com.library.app.SampleData.load(lib);
            check(lib.books.findAll().size() == 8 && lib.patrons.findAll().size() == 3, "books and patrons present");
            check(lib.inventory.branches().size() == 2, "two branches");
            check(lib.lending.activeLoans().size() == 2, "two active loans");
            check(lib.patrons.getPatron("P-0001").getBorrowingHistory().size() == 2, "Alice has history");
            Reservation r = lib.reservations.reserve("P-0001", "9780441013593"); // Dune is out with Bob
            String dune = lib.inventory.copiesOf("9780441013593").get(0).barcode();
            lib.lending.returnBook(dune, "MAIN");
            check(r.getStatus() == Reservation.Status.READY && notifications.size() == 1, "Alice notified");
        });
        test("console app: ends cleanly when input runs out", () -> {
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
            new com.library.app.ConsoleApp(newLibrary(), new java.io.ByteArrayInputStream("1\n".getBytes()),
                    new java.io.PrintStream(buf, true)).run();
            check(buf.toString().contains("Goodbye!"), "exit on EOF");
        });

        System.out.println("\n" + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    static void read(LibrarySystem lib, Patron p, String isbn) {
        LoanRecord l = lib.lending.checkout(p.getId(), isbn, "MAIN");
        lib.lending.returnBook(l.getBarcode(), "MAIN");
    }

    interface Body { void run() throws Exception; }

    static void test(String name, Body body) {
        try {
            body.run();
            passed++;
            System.out.println("PASS  " + name);
        } catch (Throwable t) {
            failed++;
            System.out.println("FAIL  " + name + " -> " + t);
        }
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    static void expect(Class<? extends Exception> type, Body body) {
        try {
            body.run();
        } catch (Exception e) {
            if (type.isInstance(e)) return;
            throw new AssertionError("expected " + type.getSimpleName() + " but got " + e);
        }
        throw new AssertionError("expected " + type.getSimpleName() + " but nothing was thrown");
    }
}
