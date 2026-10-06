package com.website.drrobertwebsite.scoring;

import com.website.drrobertwebsite.entity.AttemptResponse;
import com.website.drrobertwebsite.entity.Question;
import com.website.drrobertwebsite.entity.ScoringStrategyType;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Handles the IQ/Reasoning test: each item is right (rawValue = 1) or wrong (rawValue = 0),
 * with no dimensions and no reverse-scoring. Produces a single DimensionScore with
 * dimension = "OVERALL".
 * <p>
 * NOTE: this test's item bank and correct-answer data are not yet finalized (pending the
 * ICAR / MaRs-IB licensing decision -- see project notes), so there is deliberately no seed
 * data wired up for it yet. This strategy exists now so the scoring engine's shape is settled
 * and the eventual seed data drop-in requires no code changes here.
 * <p>
 * Whether the raw score is presented to the test-taker as a percentile, a difficulty-tier
 * breakdown, or something else is an interpretation-layer concern (see the interpretation/
 * package), not this class's job -- this class only counts right answers.
 */
@Component
public class BinaryCorrectCountScorer implements ScoringStrategy {

    private static final String OVERALL_DIMENSION = "OVERALL";

    @Override
    public ScoringStrategyType type() {
        return ScoringStrategyType.BINARY_CORRECT_COUNT;
    }

    @Override
    public List<DimensionScore> score(List<Question> questions, List<AttemptResponse> responses, int scaleMin, int scaleMax) {
        int correct = 0;
        for (AttemptResponse response : responses) {
            if (response.getRawValue() == 1) {
                correct++;
            }
        }
        return List.of(new DimensionScore(OVERALL_DIMENSION, correct,  questions.size()));
    }
}
