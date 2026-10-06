package com.website.drrobertwebsite.scoring;

import com.website.drrobertwebsite.entity.AttemptResponse;
import com.website.drrobertwebsite.entity.Question;
import com.website.drrobertwebsite.entity.ScoringStrategyType;

import java.util.List;

/**
 * One scoring algorithm. Implementations must be completely generic across tests -- they read
 * everything they need (dimensions, reverse-scoring flags, max points) from the Question and
 * AttemptResponse rows handed to them, and never hardcode a test name, dimension name, or item
 * count. This is what lets 3+ tests (Temperament, Career, Introvert/Extrovert) share a single
 * implementation instead of one copy of the same sum-and-normalize loop per test.
 */
public interface ScoringStrategy {

    ScoringStrategyType type();

    /**
     * @param questions the AssessmentTest's questions, in any order
     * @param responses the attempt's answered responses; every question is expected to have
     *                  exactly one matching response (the service layer enforces completeness
     *                  before scoring is invoked -- see TestAttemptService.submit)
     * @param scaleMin  the test's declared minimum single-item value (AssessmentTest.scaleMinValue)
     * @param scaleMax  the test's declared maximum single-item value (AssessmentTest.scaleMaxValue).
     *                  Passed explicitly rather than inferred from the responses present, since a
     *                  respondent who never picks the top option would otherwise silently corrupt
     *                  reverse-scoring.
     * @return one DimensionScore per distinct dimension found in the questions
     */
    List<DimensionScore> score(List<Question> questions, List<AttemptResponse> responses, int scaleMin, int scaleMax);
}
