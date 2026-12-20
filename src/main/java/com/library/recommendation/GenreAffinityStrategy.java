package com.library.recommendation;

import com.library.model.Book;
import com.library.model.Genre;
import com.library.model.LoanRecord;
import com.library.model.Patron;
import com.library.repository.BookRepository;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Content-based: builds genre and author frequency maps from the patron's history (plus a bonus
 * for declared preferred genres) and scores every catalogue book. O(history + catalogue).
 */
public class GenreAffinityStrategy implements RecommendationStrategy {
    static final int PREFERENCE_BONUS = 2;
    private static final double GENRE_WEIGHT = 0.7;
    private static final double AUTHOR_WEIGHT = 0.3;

    private final BookRepository books;

    public GenreAffinityStrategy(BookRepository books) {
        this.books = books;
    }

    @Override
    public Map<String, Double> score(Patron patron) {
        Map<Genre, Integer> genres = new EnumMap<>(Genre.class);
        Map<String, Integer> authors = new HashMap<>();
        for (LoanRecord loan : patron.getBorrowingHistory()) {
            books.findByIsbn(loan.getIsbn()).ifPresent(b -> {
                genres.merge(b.genre(), 1, Integer::sum);
                authors.merge(b.author(), 1, Integer::sum);
            });
        }
        patron.getPreferredGenres().forEach(g -> genres.merge(g, PREFERENCE_BONUS, Integer::sum));
        if (genres.isEmpty()) {
            return Map.of();
        }
        int maxGenre = genres.values().stream().mapToInt(Integer::intValue).max().orElse(1);
        int maxAuthor = authors.values().stream().mapToInt(Integer::intValue).max().orElse(0);

        Map<String, Double> scores = new HashMap<>();
        for (Book b : books.findAll()) {
            double s = GENRE_WEIGHT * genres.getOrDefault(b.genre(), 0) / maxGenre;
            if (maxAuthor > 0) {
                s += AUTHOR_WEIGHT * authors.getOrDefault(b.author(), 0) / maxAuthor;
            }
            if (s > 0) {
                scores.put(b.isbn(), s);
            }
        }
        return scores;
    }
}
