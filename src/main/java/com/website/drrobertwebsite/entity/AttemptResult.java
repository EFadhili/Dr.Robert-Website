package com.website.drrobertwebsite.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;

/**
 * The final, persisted score for one dimension of one {@link TestAttempt}.
 * <p>
 * For a DIMENSIONAL_PERCENTAGE test with N dimensions, submitting an attempt produces N of
 * these rows (e.g. 4 for Temperament, 6 for Career, 1 for Introvert/Extrovert -- see
 * {@code DimensionalPercentageScorer}). For a BINARY_CORRECT_COUNT test (IQ), it produces a
 * single row with {@code dimension = "OVERALL"}.
 * <p>
 * Storing one row per dimension, rather than a single JSON blob, keeps this queryable
 * (e.g. "average Career percentage across all attempts, by dimension" for the professor's own
 * reporting) without needing to parse JSON in SQL.
 */
@Entity
@Table(name = "attempt_results")
public class AttemptResult {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_attempt_id", nullable = false)
    private TestAttempt testAttempt;

    @Column(nullable = false)
    private String dimension;

    @Column(nullable = false)
    private int rawScore;

    @Column(nullable = false)
    private int maxPossible;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal percentage;

    protected AttemptResult() {
        // JPA
    }

    public AttemptResult(TestAttempt testAttempt, String dimension, int rawScore, int maxPossible, BigDecimal percentage) {
        this.testAttempt = testAttempt;
        this.dimension = dimension;
        this.rawScore = rawScore;
        this.maxPossible = maxPossible;
        this.percentage = percentage;
    }

    public String getId() { return id; }
    public TestAttempt getTestAttempt() { return testAttempt; }
    public String getDimension() { return dimension; }
    public int getRawScore() { return rawScore; }
    public int getMaxPossible() { return maxPossible; }
    public BigDecimal getPercentage() { return percentage; }
}
