package com.website.drrobertwebsite.interpretation;

import java.util.List;

/**
 * Mirrors one entry of the {@code pathwayRoutingGuide} array in the Career seed JSON, e.g.
 * {"topDimensions": ["REALISTIC", "INVESTIGATIVE"], "route": "STEM / Engineering / IT / Technical Trades"}.
 * Order of topDimensions does not matter for matching -- see PathwayRoutingResolver.
 */
public record PathwayRoute(List<String> topDimensions, String route) {
}
