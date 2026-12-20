package com.library.service;

import com.library.event.EventPublisher;
import com.library.event.LibraryEvent;
import com.library.exception.NotFoundException;
import com.library.exception.OperationNotAllowedException;
import com.library.model.BookItem;
import com.library.model.BookStatus;
import com.library.model.Branch;
import com.library.repository.BookRepository;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

/** Owns the physical copies and the branches; answers "what do we have and where is it?". */
public class InventoryService {
    private static final Logger LOG = Logger.getLogger(InventoryService.class.getName());

    private final BookRepository books;
    private final EventPublisher events;
    private final Map<String, Branch> branches = new LinkedHashMap<>();
    private final Map<String, BookItem> items = new LinkedHashMap<>();
    private final AtomicLong barcodeSeq = new AtomicLong();

    public InventoryService(BookRepository books, EventPublisher events) {
        this.books = books;
        this.events = events;
    }

    // ----- branches -----
    public Branch addBranch(String id, String name) {
        if (branches.containsKey(id)) {
            throw new com.library.exception.DuplicateEntityException("Branch already exists: " + id);
        }
        Branch branch = new Branch(id, name);
        branches.put(id, branch);
        LOG.info("Branch added: " + branch);
        return branch;
    }

    public Branch getBranch(String id) {
        Branch b = branches.get(id);
        if (b == null) {
            throw new NotFoundException("Branch", id);
        }
        return b;
    }

    public Collection<Branch> branches() {
        return List.copyOf(branches.values());
    }

    // ----- copies -----
    public List<BookItem> addCopies(String isbn, String branchId, int count) {
        if (count < 1) {
            throw new IllegalArgumentException("count must be >= 1");
        }
        if (!books.existsByIsbn(isbn)) {
            throw new NotFoundException("Book", isbn);
        }
        getBranch(branchId);
        List<BookItem> added = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            BookItem item = new BookItem(String.format("BC-%06d", barcodeSeq.incrementAndGet()), isbn, branchId);
            items.put(item.barcode(), item);
            added.add(item);
        }
        LOG.info("Added " + count + " copies of " + isbn + " to " + branchId);
        added.forEach(i -> events.publish(new LibraryEvent.CopyAdded(isbn, i.barcode(), branchId)));
        return added;
    }

    /** Only a copy sitting on the shelf can be withdrawn. */
    public void removeCopy(String barcode) {
        BookItem item = getItem(barcode);
        if (item.status() != BookStatus.AVAILABLE) {
            throw new OperationNotAllowedException("Copy " + barcode + " is " + item.status() + " and cannot be removed");
        }
        items.remove(barcode);
        LOG.info("Removed copy " + barcode);
    }

    public BookItem getItem(String barcode) {
        BookItem item = items.get(barcode);
        if (item == null) {
            throw new NotFoundException("Copy", barcode);
        }
        return item;
    }

    // ----- queries -----
    public List<BookItem> copiesOf(String isbn) {
        return items.values().stream().filter(i -> i.isbn().equals(isbn)).toList();
    }

    /** Available copies of a title; {@code branchId == null} means any branch. */
    public List<BookItem> availableCopies(String isbn, String branchId) {
        return items.values().stream()
                .filter(i -> i.isbn().equals(isbn) && i.status() == BookStatus.AVAILABLE)
                .filter(i -> branchId == null || i.branchId().equals(branchId))
                .toList();
    }

    public List<BookItem> itemsByStatus(BookStatus status) {
        return items.values().stream().filter(i -> i.status() == status).toList();
    }

    /** Counts per status; {@code branchId == null} summarises the whole library. */
    public InventorySummary summary(String branchId) {
        int[] c = new int[BookStatus.values().length];
        int total = 0;
        for (BookItem i : items.values()) {
            if (branchId == null || branchId.equals(i.branchId())) {
                c[i.status().ordinal()]++;
                total++;
            }
        }
        return new InventorySummary(total, c[BookStatus.AVAILABLE.ordinal()], c[BookStatus.BORROWED.ordinal()],
                c[BookStatus.ON_HOLD.ordinal()], c[BookStatus.IN_TRANSIT.ordinal()]);
    }
}
