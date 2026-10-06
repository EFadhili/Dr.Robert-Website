package com.website.drrobertwebsite.interpretation;

import com.website.drrobertwebsite.scoring.DimensionScore;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Reframes the single-dimension case of DimensionalPercentageScorer's output as a two-sided
 * split, e.g. "65% Extroverted / 35% Introverted" for the Introvert/Extrovert test. This is
 * purely a display transform -- the underlying number is exactly the Extraversion percentage
 * that DimensionalPercentageScorer already produced; nothing is recomputed here.
 */
@Component
public class SingleScaleSplitFormatter {

    public record ScaleSplit(String highLabel, BigDecimal highPercentage, String lowLabel, BigDecimal lowPercentage) {
    }

    public ScaleSplit format(List<DimensionScore> dimensionScores, String highLabel, String lowLabel) {
        if (dimensionScores.size() != 1) {
            throw new IllegalArgumentException(
                    "SingleScaleSplitFormatter expects exactly one dimension, got " + dimensionScores.size());
        }
        BigDecimal highPct = dimensionScores.get(0).percentage();
        BigDecimal lowPct = BigDecimal.valueOf(100).subtract(highPct);
        return new ScaleSplit(highLabel, highPct, lowLabel, lowPct);
    }
}
