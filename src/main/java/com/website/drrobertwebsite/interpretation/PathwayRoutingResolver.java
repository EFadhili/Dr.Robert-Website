package com.website.drrobertwebsite.interpretation;

import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Matches a learner's top dimensions (from SpectrumResult) against the pathway routing table
 * defined entirely in the test's own {@code pathwayRoutingJson} column (which comes straight
 * from the {@code pathwayRoutingGuide} field in the Career seed file -- see
 * career_riasec_hybrid_seed.json). No routing rule is hardcoded in Java: if the professor wants
 * to add or edit a route, that is a seed-data change only.
 * <p>
 * Matching is set-based, not order-sensitive: a learner whose top 2 are [INVESTIGATIVE,
 * REALISTIC] still matches a route defined as ["REALISTIC", "INVESTIGATIVE"].
 */
@Component
public class PathwayRoutingResolver {

    private final ObjectMapper objectMapper;


    public PathwayRoutingResolver(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Optional<String> resolve(String pathwayRoutingJson, List<String> topDimensions) {
        if (pathwayRoutingJson == null || pathwayRoutingJson.isBlank()) {
            return Optional.empty();
        }
        Set<String> learnerTop = Set.copyOf(topDimensions);

        try {
            PathwayRoute[] routes = objectMapper.readValue(pathwayRoutingJson, PathwayRoute[].class);
            for (PathwayRoute route : routes) {
                if (learnerTop.containsAll(route.topDimensions())) {
                    return Optional.of(route.route());
                }
            }
            return Optional.empty();
        } catch (Exception e) {
            throw new IllegalStateException("Malformed pathwayRoutingJson: " + e.getMessage(), e);
        }
    }
}
