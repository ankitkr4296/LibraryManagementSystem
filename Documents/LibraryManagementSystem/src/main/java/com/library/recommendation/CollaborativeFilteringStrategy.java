package com.library.recommendation;

import com.library.model.LoanRecord;
import com.library.model.Patron;
import com.library.repository.PatronRepository;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * "Patrons like you also borrowed...". Uses an inverted index (isbn -> readers) so only patrons
 * sharing at least one book with the target are visited; similarity is Jaccard overlap.
 */
public class CollaborativeFilteringStrategy implements RecommendationStrategy {
    private final PatronRepository patrons;

    public CollaborativeFilteringStrategy(PatronRepository patrons) {
        this.patrons = patrons;
    }

    @Override
    public Map<String, Double> score(Patron target) {
        Map<String, Set<String>> readByPatron = new HashMap<>();
        Map<String, Set<String>> readers = new HashMap<>();
        for (Patron p : patrons.findAll()) {
            Set<String> read = new HashSet<>();
            for (LoanRecord l : p.getBorrowingHistory()) {
                read.add(l.getIsbn());
                readers.computeIfAbsent(l.getIsbn(), k -> new HashSet<>()).add(p.getId());
            }
            readByPatron.put(p.getId(), read);
        }
        Set<String> mine = readByPatron.getOrDefault(target.getId(), Set.of());
        if (mine.isEmpty()) {
            return Map.of();
        }

        Map<String, Integer> overlap = new HashMap<>();
        for (String isbn : mine) {
            for (String other : readers.getOrDefault(isbn, Set.of())) {
                if (!other.equals(target.getId())) {
                    overlap.merge(other, 1, Integer::sum);
                }
            }
        }

        Map<String, Double> scores = new HashMap<>();
        overlap.forEach((otherId, shared) -> {
            Set<String> theirs = readByPatron.get(otherId);
            double similarity = (double) shared / (mine.size() + theirs.size() - shared);
            for (String isbn : theirs) {
                if (!mine.contains(isbn)) {
                    scores.merge(isbn, similarity, Double::sum);
                }
            }
        });
        return scores;
    }
}
