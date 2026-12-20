package com.library.app;

import com.library.event.AuditLogListener;
import com.library.event.EventPublisher;
import com.library.notification.NotificationChannel;
import com.library.notification.ReservationNotificationListener;
import com.library.recommendation.CollaborativeFilteringStrategy;
import com.library.recommendation.GenreAffinityStrategy;
import com.library.recommendation.RecommendationService;
import com.library.recommendation.RecommendationStrategy;
import com.library.recommendation.WeightedHybridStrategy;
import com.library.repository.BookRepository;
import com.library.repository.InMemoryBookRepository;
import com.library.repository.InMemoryPatronRepository;
import com.library.repository.PatronRepository;
import com.library.service.BookService;
import com.library.service.InventoryService;
import com.library.service.LendingService;
import com.library.service.PatronService;
import com.library.service.ReservationService;
import com.library.service.TransferService;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

/** Composition root: the only place that knows which concrete classes are wired together. */
public final class LibrarySystem {
    public final BookService books;
    public final PatronService patrons;
    public final InventoryService inventory;
    public final LendingService lending;
    public final ReservationService reservations;
    public final TransferService transfers;
    public final RecommendationService recommendations;
    public final EventPublisher events;

    private LibrarySystem(Clock clock, NotificationChannel channel) {
        BookRepository bookRepo = new InMemoryBookRepository();
        PatronRepository patronRepo = new InMemoryPatronRepository();
        events = new EventPublisher();

        inventory = new InventoryService(bookRepo, events);
        books = new BookService(bookRepo, inventory);
        patrons = new PatronService(patronRepo);
        lending = new LendingService(patronRepo, bookRepo, inventory, events, clock);
        reservations = new ReservationService(patronRepo, bookRepo, inventory, events, clock);
        transfers = new TransferService(inventory, events);

        Map<RecommendationStrategy, Double> blend = new LinkedHashMap<>();
        blend.put(new GenreAffinityStrategy(bookRepo), 0.4);
        blend.put(new CollaborativeFilteringStrategy(patronRepo), 0.6);
        recommendations = new RecommendationService(patronRepo, bookRepo, new WeightedHybridStrategy(blend));

        events.subscribe(new AuditLogListener());
        events.subscribe(new ReservationNotificationListener(patronRepo, bookRepo, channel));
        events.subscribe(reservations);
    }

    public static LibrarySystem create(Clock clock, NotificationChannel channel) {
        return new LibrarySystem(clock, channel);
    }
}
