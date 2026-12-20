package com.library.app;

import com.library.exception.LibraryException;
import com.library.model.Book;
import com.library.model.BookItem;
import com.library.model.Branch;
import com.library.model.Genre;
import com.library.model.LoanRecord;
import com.library.model.Patron;
import com.library.model.PatronType;
import com.library.model.Reservation;
import com.library.recommendation.Recommendation;
import java.io.InputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.stream.Collectors;

/**
 * Menu-driven console UI. It only reads input and prints results; every rule lives in the
 * services, so the UI can be replaced (web, GUI) without touching the domain.
 * Streams are injectable so the UI can be tested with scripted input.
 */
public class ConsoleApp {
    @FunctionalInterface
    private interface Action { void run(); }

    /** Thrown when input ends (Ctrl+D / piped input finished). */
    private static class InputClosed extends RuntimeException { }

    private final LibrarySystem lib;
    private final Scanner in;
    private final PrintStream out;

    public ConsoleApp(LibrarySystem lib, InputStream input, PrintStream output) {
        this.lib = lib;
        this.in = new Scanner(input);
        this.out = output;
    }

    public void run() {
        out.println("=== Library Management System ===");
        out.println("Starter data is loaded (branches MAIN/EAST, 8 books, patrons P-0001..P-0003). Dune is on loan to P-0002.");
        try {
            menu("MAIN MENU", List.of("Books", "Patrons", "Lending", "Inventory & branches",
                    "Reservations", "Branch transfers", "Recommendations"),
                    List.of(this::booksMenu, this::patronsMenu, this::lendingMenu, this::inventoryMenu,
                            this::reservationsMenu, this::transfersMenu, this::recommendationsMenu),
                    "Exit");
        } catch (InputClosed e) {
            out.println("\n(input closed)");
        }
        out.println("Goodbye!");
    }

    // ------------------------------------------------------------------ menus

    private void booksMenu() {
        menu("BOOKS", List.of("Add book", "Update book", "Remove book", "Search books", "List all books"),
                List.of(this::addBook, this::updateBook, this::removeBook, this::searchBooks, this::listBooks),
                "Back");
    }

    private void patronsMenu() {
        menu("PATRONS", List.of("Register patron", "Update patron contact", "View borrowing history",
                "Set preferred genres", "List patrons", "Remove patron"),
                List.of(this::registerPatron, this::updatePatron, this::patronHistory,
                        this::preferredGenres, this::listPatrons, this::removePatron),
                "Back");
    }

    private void lendingMenu() {
        menu("LENDING", List.of("Check out a book", "Return a book", "Show active loans", "Show overdue loans"),
                List.of(this::checkout, this::returnBook, this::activeLoans, this::overdueLoans),
                "Back");
    }

    private void inventoryMenu() {
        menu("INVENTORY & BRANCHES", List.of("Inventory summary", "Add copies of a book", "Remove a copy",
                "Show copies of a book", "Add branch", "List branches"),
                List.of(this::summary, this::addCopies, this::removeCopy, this::showCopies,
                        this::addBranch, this::listBranches),
                "Back");
    }

    private void reservationsMenu() {
        menu("RESERVATIONS", List.of("Reserve a book", "Cancel a reservation", "Show a patron's reservations",
                "Show queue length for a book"),
                List.of(this::reserve, this::cancelReservation, this::patronReservations, this::queueLength),
                "Back");
    }

    private void transfersMenu() {
        menu("BRANCH TRANSFERS", List.of("Start transfer of a copy", "Receive (complete) a transfer",
                "List copies in transit"),
                List.of(this::startTransfer, this::completeTransfer, this::inTransit),
                "Back");
    }

    private void recommendationsMenu() {
        menu("RECOMMENDATIONS", List.of("Recommend books for a patron"), List.of(this::recommend), "Back");
    }

    // ------------------------------------------------------------------ books

    private void addBook() {
        Book b = new Book(ask("ISBN (10 or 13 digits)"), ask("Title"), ask("Author"),
                askInt("Publication year"), askGenre(null));
        lib.books.addBook(b);
        out.println("Added: " + describe(b));
    }

    private void updateBook() {
        Book old = lib.books.getBook(ask("ISBN of the book to update"));
        out.println("Press Enter to keep the current value.");
        String title = askOptional("Title [" + old.title() + "]", old.title());
        String author = askOptional("Author [" + old.author() + "]", old.author());
        int year = Integer.parseInt(askOptional("Year [" + old.publicationYear() + "]",
                String.valueOf(old.publicationYear())));
        Genre genre = askGenre(old.genre());
        lib.books.updateBook(new Book(old.isbn(), title, author, year, genre));
        out.println("Updated.");
    }

    private void removeBook() {
        String isbn = ask("ISBN to remove");
        if (confirm("Remove " + lib.books.getBook(isbn).title() + " and all its shelf copies?")) {
            lib.books.removeBook(isbn);
            out.println("Removed.");
        }
    }

    private void searchBooks() {
        int by = askChoice("Search by", List.of("Title", "Author", "ISBN"));
        String q = ask("Search text");
        List<Book> found = switch (by) {
            case 1 -> lib.books.searchByTitle(q);
            case 2 -> lib.books.searchByAuthor(q);
            default -> lib.books.searchByIsbn(q);
        };
        printList(found.stream().map(this::describe).toList(), "No books found.");
    }

    private void listBooks() {
        printList(lib.books.findAll().stream().map(b -> describe(b) + "  | available: "
                + lib.inventory.availableCopies(b.isbn(), null).size() + "/"
                + lib.inventory.copiesOf(b.isbn()).size()).toList(), "The catalogue is empty.");
    }

    // ------------------------------------------------------------------ patrons

    private void registerPatron() {
        PatronType type = PatronType.values()[askChoice("Membership type", names(PatronType.values())) - 1];
        Patron p = lib.patrons.register(type, ask("Name"), ask("Email"), ask("Phone"));
        out.println("Registered " + p + " - limit " + p.maxActiveLoans() + " books, "
                + p.loanPeriodDays() + " days. Patron ID: " + p.getId());
    }

    private void updatePatron() {
        Patron p = lib.patrons.getPatron(askPatronId());
        out.println("Press Enter to keep the current value.");
        lib.patrons.updateContact(p.getId(),
                askOptional("Name [" + p.getName() + "]", p.getName()),
                askOptional("Email [" + p.getEmail() + "]", p.getEmail()),
                askOptional("Phone [" + p.getPhone() + "]", p.getPhone()));
        out.println("Updated: " + p);
    }

    private void patronHistory() {
        List<LoanRecord> history = lib.patrons.borrowingHistory(askPatronId());
        printList(history.stream().map(l -> l + "  " + titleOf(l.getIsbn())).toList(), "No borrowing history yet.");
    }

    private void preferredGenres() {
        String id = askPatronId();
        out.println("Genres: " + Arrays.toString(Genre.values()));
        String line = ask("Enter genres separated by commas");
        List<Genre> genres = new ArrayList<>();
        for (String s : line.split(",")) {
            genres.add(Genre.valueOf(s.trim().toUpperCase().replace(' ', '_')));
        }
        lib.patrons.setPreferredGenres(id, genres);
        out.println("Saved preferences: " + genres);
    }

    private void listPatrons() {
        printList(lib.patrons.findAll().stream().map(p -> p + ", active loans: " + p.getActiveLoans().size()
                + "/" + p.maxActiveLoans()).toList(), "No patrons registered.");
    }

    private void removePatron() {
        String id = askPatronId();
        if (confirm("Remove patron " + id + "?")) {
            lib.patrons.removePatron(id);
            out.println("Removed.");
        }
    }

    // ------------------------------------------------------------------ lending

    private void checkout() {
        LoanRecord l = lib.lending.checkout(askPatronId(), ask("ISBN"), askBranchId());
        out.println("Checked out " + titleOf(l.getIsbn()) + " (copy " + l.getBarcode() + "). Due " + l.getDueDate());
    }

    private void returnBook() {
        LoanRecord l = lib.lending.returnBook(ask("Copy barcode (e.g. BC-000001)"), askBranchId());
        out.println("Returned " + titleOf(l.getIsbn()) + (l.getReturnDate().isAfter(l.getDueDate()) ? " (LATE)" : "") + ".");
    }

    private void activeLoans() {
        printList(lib.lending.activeLoans().stream().map(l -> l + "  " + titleOf(l.getIsbn())).toList(),
                "No active loans.");
    }

    private void overdueLoans() {
        printList(lib.lending.overdueLoans().stream().map(l -> l + "  " + titleOf(l.getIsbn())).toList(),
                "No overdue loans.");
    }

    // ------------------------------------------------------------------ inventory

    private void summary() {
        String branch = askOptional("Branch ID (Enter for all branches)", "");
        out.println(lib.inventory.summary(branch.isBlank() ? null : lib.inventory.getBranch(branch).id()));
    }

    private void addCopies() {
        String isbn = ask("ISBN");
        List<BookItem> added = lib.inventory.addCopies(Book.normalizeIsbn(isbn), askBranchId(), askInt("Number of copies"));
        out.println("Added copies: " + added.stream().map(BookItem::barcode).collect(Collectors.joining(", ")));
    }

    private void removeCopy() {
        lib.inventory.removeCopy(ask("Copy barcode"));
        out.println("Copy removed.");
    }

    private void showCopies() {
        printList(lib.inventory.copiesOf(Book.normalizeIsbn(ask("ISBN"))).stream().map(BookItem::toString).toList(),
                "No copies.");
    }

    private void addBranch() {
        out.println("Created " + lib.inventory.addBranch(ask("Branch ID (e.g. MAIN)"), ask("Branch name")));
    }

    private void listBranches() {
        printList(lib.inventory.branches().stream().map(b -> b.id() + " - " + b.name()).toList(), "No branches yet.");
    }

    // ------------------------------------------------------------------ reservations

    private void reserve() {
        Reservation r = lib.reservations.reserve(askPatronId(), ask("ISBN"));
        out.println("Reserved. " + r + ", queue length: " + lib.reservations.queueLength(r.getIsbn()));
    }

    private void cancelReservation() {
        lib.reservations.cancel(ask("Reservation ID (e.g. R-00001)"));
        out.println("Cancelled.");
    }

    private void patronReservations() {
        printList(lib.reservations.reservationsOf(askPatronId()).stream().map(Reservation::toString).toList(),
                "No reservations.");
    }

    private void queueLength() {
        out.println("People waiting: " + lib.reservations.queueLength(ask("ISBN")));
    }

    // ------------------------------------------------------------------ transfers

    private void startTransfer() {
        BookItem item = lib.transfers.initiate(ask("Copy barcode"), askBranchId());
        out.println("In transit to " + item.destinationBranchId() + ".");
    }

    private void completeTransfer() {
        BookItem item = lib.transfers.complete(ask("Copy barcode"));
        out.println("Received at " + item.branchId() + ".");
    }

    private void inTransit() {
        printList(lib.transfers.inTransit().stream().map(BookItem::toString).toList(), "Nothing in transit.");
    }

    // ------------------------------------------------------------------ recommendations

    private void recommend() {
        String id = askPatronId();
        List<Recommendation> recs = lib.recommendations.recommend(id, askInt("How many suggestions"));
        printList(recs.stream().map(r -> String.format("%-45s score %.2f", r.book().title(), r.score())).toList(),
                "No recommendations yet - borrow some books or set preferred genres first.");
    }

    // ------------------------------------------------------------------ helpers

    private void menu(String title, List<String> labels, List<Action> actions, String exitLabel) {
        while (true) {
            out.println("\n--- " + title + " ---");
            for (int i = 0; i < labels.size(); i++) {
                out.println("  " + (i + 1) + ". " + labels.get(i));
            }
            out.println("  0. " + exitLabel);
            String line = ask("Choose").trim();
            int choice;
            try {
                choice = Integer.parseInt(line);
            } catch (NumberFormatException e) {
                out.println("Please enter a number from the menu.");
                continue;
            }
            if (choice == 0) {
                return;
            }
            if (choice < 1 || choice > actions.size()) {
                out.println("Please enter a number from the menu.");
                continue;
            }
            try {
                actions.get(choice - 1).run();
            } catch (LibraryException | IllegalArgumentException | NoSuchElementException e) {
                if (e instanceof NoSuchElementException) {
                    throw new InputClosed();
                }
                out.println("! " + e.getMessage());
            }
        }
    }

    private String ask(String prompt) {
        out.print(prompt + ": ");
        out.flush();
        if (!in.hasNextLine()) {
            throw new InputClosed();
        }
        return in.nextLine().trim();
    }

    private String askOptional(String prompt, String fallback) {
        String s = ask(prompt);
        return s.isEmpty() ? fallback : s;
    }

    private int askInt(String prompt) {
        while (true) {
            String s = ask(prompt);
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException e) {
                out.println("Please enter a whole number.");
            }
        }
    }

    private int askChoice(String prompt, List<String> options) {
        for (int i = 0; i < options.size(); i++) {
            out.println("  " + (i + 1) + ". " + options.get(i));
        }
        while (true) {
            int n = askInt(prompt);
            if (n >= 1 && n <= options.size()) {
                return n;
            }
            out.println("Choose a number between 1 and " + options.size() + ".");
        }
    }

    private Genre askGenre(Genre current) {
        List<String> names = names(Genre.values());
        if (current == null) {
            return Genre.values()[askChoice("Genre", names) - 1];
        }
        out.println("Genres: " + names.stream().map(n -> (names.indexOf(n) + 1) + "=" + n).collect(Collectors.joining(" ")));
        String s = askOptional("Genre number [" + current + "]", "");
        return s.isEmpty() ? current : Genre.values()[Integer.parseInt(s) - 1];
    }

    private String askPatronId() {
        return ask("Patron ID (e.g. P-0001)");
    }

    private String askBranchId() {
        Collection<Branch> branches = lib.inventory.branches();
        return ask("Branch ID " + branches.stream().map(Branch::id).toList());
    }

    private boolean confirm(String question) {
        return ask(question + " (y/n)").equalsIgnoreCase("y");
    }

    private void printList(List<String> lines, String emptyMessage) {
        if (lines.isEmpty()) {
            out.println(emptyMessage);
        } else {
            lines.forEach(l -> out.println("  " + l));
        }
    }

    private String describe(Book b) {
        return b.isbn() + " | " + b.title() + " | " + b.author() + " | " + b.publicationYear() + " | " + b.genre();
    }

    private String titleOf(String isbn) {
        try {
            return "(" + lib.books.getBook(isbn).title() + ")";
        } catch (LibraryException e) {
            return "";
        }
    }

    private static List<String> names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toList();
    }
}
