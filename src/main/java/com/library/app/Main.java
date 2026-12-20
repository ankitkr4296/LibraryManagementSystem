package com.library.app;

import com.library.model.Book;
import com.library.model.BookItem;
import com.library.model.Genre;
import com.library.model.LoanRecord;
import com.library.model.Patron;
import com.library.model.PatronType;
import com.library.model.Reservation;
import com.library.notification.ConsoleNotificationChannel;
import com.library.recommendation.Recommendation;
import java.time.Clock;
import java.util.List;
import java.util.logging.Level;

/**
 * Entry point. Default: interactive console menu preloaded with {@link SampleData} ({@code --no-sample-data} starts empty). With {@code --demo}: a scripted walkthrough of every
 * feature. Add {@code --verbose} to also print INFO logs on the console.
 */
public final class Main {
    private static final String DUNE = "9780441013593";
    private static final String CLEAN_CODE = "9780132350884";
    private static final String EFFECTIVE_JAVA = "9780134685991";
    private static final String PATTERNS = "9780201633610";
    private static final String HOBBIT = "9780547928227";
    private static final String SAPIENS = "9780062316110";
    private static final String COSMOS = "9780345539434";
    private static final String FOUNDATION = "9780553293357";

    public static void main(String[] args) {
        List<String> flags = List.of(args);
        LoggingConfig.init(flags.contains("--verbose") ? Level.INFO : Level.WARNING);
        LibrarySystem lib = LibrarySystem.create(Clock.systemDefaultZone(), new ConsoleNotificationChannel());
        if (flags.contains("--demo")) {
            run(lib);                      // the demo builds its own data
        } else {
            if (!flags.contains("--no-sample-data")) {
                SampleData.load(lib);    // remove this line (and the class) to start empty
            }
            new ConsoleApp(lib, System.in, System.out).run();
        }
    }

    private static void run(LibrarySystem lib) {

        section("1. Branches, catalogue and copies");
        lib.inventory.addBranch("MAIN", "Central Library");
        lib.inventory.addBranch("EAST", "East Branch");
        lib.books.addBook(new Book(CLEAN_CODE, "Clean Code", "Robert C. Martin", 2008, Genre.TECHNOLOGY));
        lib.books.addBook(new Book(EFFECTIVE_JAVA, "Effective Java", "Joshua Bloch", 2018, Genre.TECHNOLOGY));
        lib.books.addBook(new Book(PATTERNS, "Design Patterns", "Erich Gamma", 1994, Genre.TECHNOLOGY));
        lib.books.addBook(new Book(DUNE, "Dune", "Frank Herbert", 1965, Genre.FICTION));
        lib.books.addBook(new Book(FOUNDATION, "Foundation", "Isaac Asimov", 1951, Genre.FICTION));
        lib.books.addBook(new Book(HOBBIT, "The Hobbit", "J.R.R. Tolkien", 1937, Genre.FANTASY));
        lib.books.addBook(new Book(SAPIENS, "Sapiens", "Yuval Noah Harari", 2011, Genre.HISTORY));
        lib.books.addBook(new Book(COSMOS, "Cosmos", "Carl Sagan", 1980, Genre.SCIENCE));
        lib.inventory.addCopies(CLEAN_CODE, "MAIN", 2);
        lib.inventory.addCopies(EFFECTIVE_JAVA, "MAIN", 1);
        lib.inventory.addCopies(PATTERNS, "MAIN", 1);
        lib.inventory.addCopies(DUNE, "MAIN", 1);          // single copy -> good for the reservation demo
        lib.inventory.addCopies(FOUNDATION, "EAST", 1);
        lib.inventory.addCopies(HOBBIT, "EAST", 1);
        lib.inventory.addCopies(SAPIENS, "MAIN", 1);
        lib.inventory.addCopies(COSMOS, "EAST", 1);
        System.out.println("Inventory: " + lib.inventory.summary(null));

        section("2. Search");
        System.out.println("Title  'code'   -> " + titles(lib.books.searchByTitle("code")));
        System.out.println("Author 'asimov' -> " + titles(lib.books.searchByAuthor("asimov")));
        System.out.println("ISBN   978-0-44101-359-3 -> " + titles(lib.books.searchByIsbn("978-0-44101-359-3")));
        lib.books.updateBook(new Book(PATTERNS, "Design Patterns: Elements of Reusable OO Software",
                "Erich Gamma", 1994, Genre.TECHNOLOGY));
        System.out.println("After update   -> " + titles(lib.books.searchByTitle("elements")));

        section("3. Patrons");
        Patron alice = lib.patrons.register(PatronType.STUDENT, "Alice", "alice@example.com", "111");
        Patron bob = lib.patrons.register(PatronType.FACULTY, "Bob", "bob@example.com", "222");
        Patron carol = lib.patrons.register(PatronType.REGULAR, "Carol", "carol@example.com", "333");
        lib.patrons.updateContact(carol.getId(), "Carol Danvers", "carol.d@example.com", "444");
        System.out.println(alice + "\n" + bob + "\n" + carol);

        section("4. Checkout, return and inventory");
        LoanRecord loan = lib.lending.checkout(alice.getId(), CLEAN_CODE, "MAIN");
        lib.lending.checkout(alice.getId(), EFFECTIVE_JAVA, "MAIN");
        lib.lending.checkout(bob.getId(), CLEAN_CODE, "MAIN");
        lib.lending.checkout(bob.getId(), PATTERNS, "MAIN");
        System.out.println("Alice checked out: " + loan);
        System.out.println("Inventory: " + lib.inventory.summary(null));
        lib.lending.returnBook(loan.getBarcode(), "MAIN");
        System.out.println("Alice history: " + lib.patrons.borrowingHistory(alice.getId()));
        try {
            lib.lending.checkout(carol.getId(), EFFECTIVE_JAVA, "MAIN");
        } catch (RuntimeException e) {
            System.out.println("Expected refusal: " + e.getMessage());
        }

        section("5. Reservation + notification");
        lib.lending.checkout(alice.getId(), DUNE, "MAIN");
        Reservation res = lib.reservations.reserve(bob.getId(), DUNE);
        System.out.println(res + ", queue length = " + lib.reservations.queueLength(DUNE));
        String duneCopy = lib.inventory.copiesOf(DUNE).get(0).barcode();
        lib.lending.returnBook(duneCopy, "MAIN");   // triggers the notification to Bob
        System.out.println("Dune copy status: " + lib.inventory.getItem(duneCopy).status());
        lib.lending.checkout(bob.getId(), DUNE, "MAIN");
        System.out.println("Reservation now: " + res.getStatus());

        section("6. Transfer between branches");
        BookItem sapiens = lib.inventory.copiesOf(SAPIENS).get(0);
        lib.transfers.initiate(sapiens.barcode(), "EAST");
        System.out.println("In transit: " + lib.transfers.inTransit());
        lib.transfers.complete(sapiens.barcode());
        System.out.println("MAIN: " + lib.inventory.summary("MAIN") + "\nEAST: " + lib.inventory.summary("EAST"));

        section("7. Recommendations for Carol (prefers FICTION/FANTASY)");
        lib.lending.checkout(carol.getId(), FOUNDATION, "EAST");
        lib.patrons.setPreferredGenres(carol.getId(), List.of(Genre.FICTION, Genre.FANTASY));
        for (Recommendation r : lib.recommendations.recommend(carol.getId(), 3)) {
            System.out.printf("  %-45s score %.2f%n", r.book().title(), r.score());
        }
        System.out.println("\nDone. Re-run with --verbose to see the log output, or without --demo for the interactive menu.");
    }

    private static List<String> titles(List<Book> books) {
        return books.stream().map(Book::title).toList();
    }

    private static void section(String title) {
        System.out.println("\n=== " + title + " ===");
    }
}
