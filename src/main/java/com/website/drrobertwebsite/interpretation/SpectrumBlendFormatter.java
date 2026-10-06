package com.website.drrobertwebsite.interpretation;

import com.website.drrobertwebsite.scoring.DimensionScore;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * Shared by Temperament (topN = 2, "primary and secondary") and Career (topN = 2 or 3, feeds
 * PathwayRoutingResolver). Sorting by percentage rather than raw score is what makes this fair
 * across dimensions that might end up with different max-possible values in the future (e.g.
 * if the professor later wants an uneven number of items per temperament).
 */
@Component
public class SpectrumBlendFormatter {

    public SpectrumResult format(List<DimensionScore> dimensionScores, int topN) {
        List<DimensionScore> sorted = dimensionScores.stream()
                .sorted(Comparator.comparing(DimensionScore::percentage).reversed())
                .toList();

        List<String> top = sorted.stream()
                .limit(topN)
                .map(DimensionScore::dimension)
                .toList();

        return new SpectrumResult(dimensionScores, top);
    }
}
