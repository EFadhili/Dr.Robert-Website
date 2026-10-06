package com.website.drrobertwebsite.scoring;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The result of scoring one dimension of one attempt. Immutable value object -- a scoring
 * strategy never touches the database directly; it hands back a list of these, and the caller
 * (TestAttemptService) is responsible for persisting them as {@code AttemptResult} rows.
 */
public record DimensionScore(String dimension, int rawScore, int maxPossible) {

    public BigDecimal percentage() {
        if (maxPossible == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(rawScore)
                .divide(BigDecimal.valueOf(maxPossible), 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP);
    }
}
