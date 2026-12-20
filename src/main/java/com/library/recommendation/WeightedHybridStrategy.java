package com.library.recommendation;

import com.library.model.Patron;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Composite strategy: normalises each sub-strategy's scores to [0,1] and blends them by weight. */
public class WeightedHybridStrategy implements RecommendationStrategy {
    private final Map<RecommendationStrategy, Double> weighted;

    public WeightedHybridStrategy(Map<RecommendationStrategy, Double> weighted) {
        this.weighted = new LinkedHashMap<>(weighted);
    }

    @Override
    public Map<String, Double> score(Patron patron) {
        Map<String, Double> combined = new HashMap<>();
        weighted.forEach((strategy, weight) -> {
            Map<String, Double> scores = strategy.score(patron);
            double max = scores.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
            if (max > 0) {
                scores.forEach((isbn, s) -> combined.merge(isbn, weight * s / max, Double::sum));
            }
        });
        return combined;
    }
}
