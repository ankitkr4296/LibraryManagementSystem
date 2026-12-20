package com.library.service;

import com.library.event.EventPublisher;
import com.library.event.LibraryEvent;
import com.library.event.LibraryEventListener;
import com.library.exception.DuplicateEntityException;
import com.library.exception.NotFoundException;
import com.library.exception.OperationNotAllowedException;
import com.library.model.Book;
import com.library.model.BookItem;
import com.library.model.Patron;
import com.library.model.Reservation;
import com.library.repository.BookRepository;
import com.library.repository.PatronRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

/**
 * FIFO reservation queues per title. It is itself an Observer: whenever a copy becomes
 * available (return, transfer arrival, new copy) it puts the copy on hold for the first
 * waiting patron and publishes {@code ReservationReady}, which the notification listener sends out.
 */
public class ReservationService implements LibraryEventListener {
    private static final Logger LOG = Logger.getLogger(ReservationService.class.getName());

    private final PatronRepository patrons;
    private final BookRepository books;
    private final InventoryService inventory;
    private final EventPublisher events;
    private final Clock clock;
    private final Map<String, Reservation> reservations = new LinkedHashMap<>();
    private final Map<String, Deque<Reservation>> queues = new HashMap<>();
    private final AtomicLong seq = new AtomicLong();

    public ReservationService(PatronRepository patrons, BookRepository books, InventoryService inventory,
                              EventPublisher events, Clock clock) {
        this.patrons = patrons;
        this.books = books;
        this.inventory = inventory;
        this.events = events;
        this.clock = clock;
    }

    public Reservation reserve(String patronId, String isbn) {
        String key = Book.normalizeIsbn(isbn);
        Patron patron = patrons.findById(patronId).orElseThrow(() -> new NotFoundException("Patron", patronId));
        books.findByIsbn(key).orElseThrow(() -> new NotFoundException("Book", key));

        if (inventory.copiesOf(key).isEmpty()) {
            throw new OperationNotAllowedException("The library owns no copies of " + key);
        }
        if (!inventory.availableCopies(key, null).isEmpty()) {
            throw new OperationNotAllowedException("A copy of " + key + " is available - check it out instead");
        }
        if (patron.getActiveLoans().stream().anyMatch(l -> l.getIsbn().equals(key))) {
            throw new OperationNotAllowedException(patron.getName() + " already has " + key + " on loan");
        }
        if (activeReservation(patronId, key) != null) {
            throw new DuplicateEntityException(patron.getName() + " already reserved " + key);
        }

        Reservation r = new Reservation(String.format("R-%05d", seq.incrementAndGet()), patronId, key,
                Instant.now(clock));
        reservations.put(r.getId(), r);
        queues.computeIfAbsent(key, k -> new ArrayDeque<>()).addLast(r);
        LOG.info("Reservation placed: " + r + " (queue position " + queues.get(key).size() + ")");
        events.publish(new LibraryEvent.ReservationPlaced(r));
        return r;
    }

    public void cancel(String reservationId) {
        Reservation r = reservations.get(reservationId);
        if (r == null) {
            throw new NotFoundException("Reservation", reservationId);
        }
        if (!r.isActive()) {
            throw new OperationNotAllowedException("Reservation " + reservationId + " is already " + r.getStatus());
        }
        boolean wasReady = r.getStatus() == Reservation.Status.READY;
        if (wasReady) {
            inventory.getItem(r.getReadyBarcode()).releaseHold();
        } else {
            queues.get(r.getIsbn()).remove(r);
        }
        r.markCancelled();
        LOG.info("Reservation cancelled: " + r);
        events.publish(new LibraryEvent.ReservationCancelled(r));
        if (wasReady) {
            assignAvailableCopies(r.getIsbn());
        }
    }

    public int queueLength(String isbn) {
        Deque<Reservation> q = queues.get(Book.normalizeIsbn(isbn));
        return q == null ? 0 : q.size();
    }

    public List<Reservation> reservationsOf(String patronId) {
        return reservations.values().stream().filter(r -> r.getPatronId().equals(patronId)).toList();
    }

    // ----- Observer: react to inventory changes -----
    @Override
    public void onEvent(LibraryEvent event) {
        if (event instanceof LibraryEvent.BookReturned e) {
            assignAvailableCopies(e.loan().getIsbn());
        } else if (event instanceof LibraryEvent.TransferCompleted e) {
            assignAvailableCopies(e.isbn());
        } else if (event instanceof LibraryEvent.CopyAdded e) {
            assignAvailableCopies(e.isbn());
        } else if (event instanceof LibraryEvent.BookCheckedOut e) {
            fulfil(e.loan().getPatronId(), e.loan().getIsbn(), e.loan().getBarcode());
        }
    }

    private void assignAvailableCopies(String isbn) {
        Deque<Reservation> queue = queues.get(isbn);
        if (queue == null || queue.isEmpty()) {
            return;
        }
        for (BookItem item : inventory.availableCopies(isbn, null)) {
            Reservation next = queue.pollFirst();
            if (next == null) {
                break;
            }
            item.placeHold(next.getPatronId());
            next.markReady(item.barcode(), item.branchId());
            LOG.info("Copy " + item.barcode() + " held for " + next);
            events.publish(new LibraryEvent.ReservationReady(next));
        }
    }

    private void fulfil(String patronId, String isbn, String borrowedBarcode) {
        Reservation r = activeReservation(patronId, isbn);
        if (r == null) {
            return;
        }
        if (r.getStatus() == Reservation.Status.WAITING) {
            queues.get(isbn).remove(r);
        } else if (!borrowedBarcode.equals(r.getReadyBarcode())) {
            inventory.getItem(r.getReadyBarcode()).releaseHold();
            r.markFulfilled();
            assignAvailableCopies(isbn);
            return;
        }
        r.markFulfilled();
    }

    private Reservation activeReservation(String patronId, String isbn) {
        return reservations.values().stream()
                .filter(r -> r.isActive() && r.getPatronId().equals(patronId) && r.getIsbn().equals(isbn))
                .findFirst().orElse(null);
    }
}
