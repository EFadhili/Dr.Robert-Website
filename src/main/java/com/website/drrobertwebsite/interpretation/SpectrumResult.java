package com.website.drrobertwebsite.interpretation;

import com.website.drrobertwebsite.scoring.DimensionScore;

import java.util.List;

/**
 * The full percentage spectrum across every dimension of a test, plus the top N dimensions
 * called out separately as the headline result -- used by Temperament (top 2 = primary/
 * secondary) and Career (top 2-3 = the pathway-routing lookup key). Deliberately never drops
 * the non-top dimensions: per the agreed design, every temperament/interest is shown, not just
 * the "winner".
 */
public record SpectrumResult(List<DimensionScore> allDimensions, List<String> topDimensions) {
}
