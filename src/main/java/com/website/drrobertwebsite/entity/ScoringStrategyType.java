package com.website.drrobertwebsite.entity;

/**
 * Identifies which scoring algorithm applies to a test.
 * <p>
 * DIMENSIONAL_PERCENTAGE covers Temperament, Career (RIASEC) and Introvert/Extrovert (IPIP):
 * every item belongs to a dimension, items may be reverse-scored, and each dimension is
 * normalized to a percentage of its own maximum. A test with a single dimension (like IPIP)
 * is just the one-dimension case of the same math.
 * <p>
 * BINARY_CORRECT_COUNT covers the IQ/Reasoning test: each item is simply right or wrong.
 */
public enum ScoringStrategyType {
    DIMENSIONAL_PERCENTAGE,
    BINARY_CORRECT_COUNT
}
