package com.library.notification;

import com.library.event.LibraryEvent;
import com.library.event.LibraryEventListener;
import com.library.model.Book;
import com.library.model.Reservation;
import com.library.repository.BookRepository;
import com.library.repository.PatronRepository;

/** Tells a patron when the book they reserved is waiting for them. */
public class ReservationNotificationListener implements LibraryEventListener {
    private final PatronRepository patrons;
    private final BookRepository books;
    private final NotificationChannel channel;

    public ReservationNotificationListener(PatronRepository patrons, BookRepository books,
                                           NotificationChannel channel) {
        this.patrons = patrons;
        this.books = books;
        this.channel = channel;
    }

    @Override
    public void onEvent(LibraryEvent event) {
        if (event instanceof LibraryEvent.ReservationReady ready) {
            Reservation r = ready.reservation();
            String title = books.findByIsbn(r.getIsbn()).map(Book::title).orElse(r.getIsbn());
            patrons.findById(r.getPatronId()).ifPresent(p -> channel.send(p,
                    "Your reserved book '" + title + "' is now available at branch "
                            + r.getReadyBranchId() + " (copy " + r.getReadyBarcode() + ")."));
        }
    }
}
