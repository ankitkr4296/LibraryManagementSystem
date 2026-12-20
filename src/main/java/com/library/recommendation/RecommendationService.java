package com.library.recommendation;

import com.library.exception.NotFoundException;
import com.library.model.LoanRecord;
import com.library.model.Patron;
import com.library.repository.BookRepository;
import com.library.repository.PatronRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.logging.Logger;

/** Ranks strategy scores and returns the top-k unread books using a bounded min-heap: O(n log k). */
public class RecommendationService {
    private static final Logger LOG = Logger.getLogger(RecommendationService.class.getName());
    private static final Comparator<Recommendation> BEST_FIRST =
            Comparator.comparingDouble(Recommendation::score).reversed()
                    .thenComparing(r -> r.book().title());

    private final PatronRepository patrons;
    private final BookRepository books;
    private final RecommendationStrategy strategy;

    public RecommendationService(PatronRepository patrons, BookRepository books, RecommendationStrategy strategy) {
        this.patrons = patrons;
        this.books = books;
        this.strategy = strategy;
    }

    public List<Recommendation> recommend(String patronId, int limit) {
        Patron patron = patrons.findById(patronId).orElseThrow(() -> new NotFoundException("Patron", patronId));
        if (limit < 1) {
            return List.of();
        }
        Set<String> alreadyRead = new HashSet<>();
        for (LoanRecord l : patron.getBorrowingHistory()) {
            alreadyRead.add(l.getIsbn());
        }

        PriorityQueue<Recommendation> heap = new PriorityQueue<>(BEST_FIRST.reversed()); // worst on top
        for (Map.Entry<String, Double> e : strategy.score(patron).entrySet()) {
            if (alreadyRead.contains(e.getKey())) {
                continue;
            }
            books.findByIsbn(e.getKey()).ifPresent(b -> {
                heap.add(new Recommendation(b, e.getValue()));
                if (heap.size() > limit) {
                    heap.poll();
                }
            });
        }
        List<Recommendation> result = new ArrayList<>(heap);
        result.sort(BEST_FIRST);
        LOG.info("Generated " + result.size() + " recommendations for " + patronId);
        return result;
    }
}
