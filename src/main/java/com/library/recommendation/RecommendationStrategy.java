package com.library.recommendation;

import com.library.model.Patron;
import java.util.Map;

/** Strategy pattern: scores candidate books (ISBN -> relevance) for a patron. */
public interface RecommendationStrategy {
    Map<String, Double> score(Patron patron);
}
