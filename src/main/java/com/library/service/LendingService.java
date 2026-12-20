package com.library.service;

import com.library.event.EventPublisher;
import com.library.event.LibraryEvent;
import com.library.exception.NotFoundException;
import com.library.exception.OperationNotAllowedException;
import com.library.model.Book;
import com.library.model.BookItem;
import com.library.model.BookStatus;
import com.library.model.LoanRecord;
import com.library.model.Patron;
import com.library.repository.BookRepository;
import com.library.repository.PatronRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

/** Checkout and return. Loan limits and periods come from the patron (polymorphism). */
public class LendingService {
    private static final Logger LOG = Logger.getLogger(LendingService.class.getName());

    private final PatronRepository patrons;
    private final BookRepository books;
    private final InventoryService inventory;
    private final EventPublisher events;
    private final Clock clock;
    private final Map<String, LoanRecord> activeLoansByBarcode = new LinkedHashMap<>();
    private final AtomicLong loanSeq = new AtomicLong();

    public LendingService(PatronRepository patrons, BookRepository books, InventoryService inventory,
                          EventPublisher events, Clock clock) {
        this.patrons = patrons;
        this.books = books;
        this.inventory = inventory;
        this.events = events;
        this.clock = clock;
    }

    public LoanRecord checkout(String patronId, String isbn, String branchId) {
        String key = Book.normalizeIsbn(isbn);
        Patron patron = patrons.findById(patronId).orElseThrow(() -> new NotFoundException("Patron", patronId));
        books.findByIsbn(key).orElseThrow(() -> new NotFoundException("Book", key));
        inventory.getBranch(branchId);

        List<LoanRecord> active = patron.getActiveLoans();
        if (active.size() >= patron.maxActiveLoans()) {
            throw new OperationNotAllowedException(patron.getName() + " has reached the limit of "
                    + patron.maxActiveLoans() + " loans");
        }
        if (active.stream().anyMatch(l -> l.getIsbn().equals(key))) {
            throw new OperationNotAllowedException(patron.getName() + " already has a copy of " + key);
        }

        BookItem item = pickCopy(patronId, key, branchId);
        item.markBorrowed();
        LocalDate today = LocalDate.now(clock);
        LoanRecord loan = new LoanRecord(String.format("L-%05d", loanSeq.incrementAndGet()), patronId,
                item.barcode(), key, branchId, today, today.plusDays(patron.loanPeriodDays()));
        patron.recordLoan(loan);
        activeLoansByBarcode.put(item.barcode(), loan);
        LOG.info("Checkout: " + loan);
        events.publish(new LibraryEvent.BookCheckedOut(loan));
        return loan;
    }

    /** Returns a copy, optionally at a different branch than it was borrowed from. */
    public LoanRecord returnBook(String barcode, String atBranchId) {
        LoanRecord loan = activeLoansByBarcode.get(barcode);
        if (loan == null) {
            throw new OperationNotAllowedException("Copy " + barcode + " is not currently on loan");
        }
        BookItem item = inventory.getItem(barcode);
        inventory.getBranch(atBranchId);

        item.markReturned(atBranchId);
        loan.markReturned(LocalDate.now(clock));
        activeLoansByBarcode.remove(barcode);
        LOG.info("Return: " + loan + (loan.getDueDate().isBefore(loan.getReturnDate()) ? " (LATE)" : ""));
        events.publish(new LibraryEvent.BookReturned(loan, atBranchId));
        return loan;
    }

    public List<LoanRecord> activeLoans() {
        return List.copyOf(activeLoansByBarcode.values());
    }

    public List<LoanRecord> overdueLoans() {
        LocalDate today = LocalDate.now(clock);
        return activeLoansByBarcode.values().stream().filter(l -> l.isOverdue(today)).toList();
    }

    /** Prefers a copy held for this patron, otherwise any shelf copy at the branch. */
    private BookItem pickCopy(String patronId, String isbn, String branchId) {
        List<BookItem> here = inventory.copiesOf(isbn).stream()
                .filter(i -> i.branchId().equals(branchId)).toList();
        return here.stream()
                .filter(i -> i.status() == BookStatus.ON_HOLD && patronId.equals(i.heldForPatronId()))
                .findFirst()
                .or(() -> here.stream().filter(i -> i.status() == BookStatus.AVAILABLE).findFirst())
                .orElseThrow(() -> new OperationNotAllowedException(
                        "No copy of " + isbn + " available at branch " + branchId + " - consider reserving it"));
    }
}
