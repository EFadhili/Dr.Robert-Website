package com.website.drrobertwebsite.scoring;

import com.website.drrobertwebsite.entity.AttemptResponse;
import com.website.drrobertwebsite.entity.Question;
import com.website.drrobertwebsite.entity.ScoringStrategyType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Handles every test whose items belong to one or more named dimensions, each summed and
 * normalized to a percentage: Temperament (4 dimensions), Career/RIASEC (6 dimensions), and
 * Introvert/Extrovert (1 dimension -- IPIP's Extraversion scale is just the one-dimension case
 * of this same math, which is why it does not need its own scorer).
 * <p>
 * Reverse-scored items are flipped using {@code (scaleMin + scaleMax) - rawValue}, so this
 * works whether the underlying scale is 0-2 (the CBC-learner tests) or 1-5 (a future
 * adult-facing scale) without any test-specific code.
 * <p>
 * This class never mentions "Sanguine", "Realistic", or any other dimension name -- every
 * dimension it produces a score for comes entirely from what is present on the Question rows
 * it is given, which in turn comes entirely from seed data (see seed/TestSeedLoader). Adding,
 * removing, or renaming a dimension for any of these three tests is purely a seed-data change.
 */
@Component
public class DimensionalPercentageScorer implements ScoringStrategy {

    @Override
    public ScoringStrategyType type() {
        return ScoringStrategyType.DIMENSIONAL_PERCENTAGE;
    }

    @Override
    public List<DimensionScore> score(List<Question> questions,
                                      List<AttemptResponse> responses,
                                      int scaleMin,
                                      int scaleMax) {

        Map<String, Integer> rawValueByQuestionId = responses.stream()
                .collect(Collectors.toMap(r -> r.getQuestion().getId(), AttemptResponse::getRawValue));

        Map<String, Integer> rawTotalByDimension  = new LinkedHashMap<>();
        Map<String, Integer> maxPossibleByDimension = new LinkedHashMap<>();

        for (Question question : questions) {
            String dimension = question.getDimension();
            if (dimension == null) {
                continue;
            }

            Integer rawValue = rawValueByQuestionId.get(question.getId());
            if (rawValue == null) {
                throw new IllegalStateException("Missing response for question " + question.getId()
                        + " -- the service layer must guarantee completeness before scoring.");
            }
            if (rawValue < scaleMin || rawValue > scaleMax) {
                throw new IllegalArgumentException("Response value " + rawValue + " for question "
                        + question.getId() + " is outside the declared scale ["
                        + scaleMin + ", " + scaleMax + "]");
            }

            int adjusted = question.isReverseScored()
                    ? (scaleMin + scaleMax) - rawValue
                    : rawValue;

            rawTotalByDimension.merge(dimension, adjusted, Integer::sum);
            maxPossibleByDimension.merge(dimension, scaleMax, Integer::sum);
        }

        List<DimensionScore> results = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : rawTotalByDimension.entrySet()) {
            String dimension = entry.getKey();
            results.add(new DimensionScore(
                    dimension,
                    entry.getValue(),
                    maxPossibleByDimension.get(dimension)));
        }
        return results;
    }
}