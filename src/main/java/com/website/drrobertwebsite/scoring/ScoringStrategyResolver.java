package com.website.drrobertwebsite.scoring;

import com.website.drrobertwebsite.entity.ScoringStrategyType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Picks the right ScoringStrategy bean for a test's declared {@code scoringStrategy} type.
 * Spring injects every ScoringStrategy implementation on the classpath automatically -- adding
 * a third strategy later means writing the class and marking it @Component; nothing here needs
 * to change.
 */
@Component
public class ScoringStrategyResolver {

    private final Map<ScoringStrategyType, ScoringStrategy> strategiesByType;

    public ScoringStrategyResolver(List<ScoringStrategy> strategies) {
        this.strategiesByType = strategies.stream()
                .collect(Collectors.toMap(ScoringStrategy::type, Function.identity()));
    }

    public ScoringStrategy resolve(ScoringStrategyType type) {
        ScoringStrategy strategy = strategiesByType.get(type);
        if (strategy == null) {
            throw new IllegalStateException("No ScoringStrategy registered for type " + type);
        }
        return strategy;
    }
}
