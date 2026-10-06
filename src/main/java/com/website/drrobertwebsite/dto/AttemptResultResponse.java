package com.website.drrobertwebsite.dto;

import java.math.BigDecimal;
import java.util.List;

public record AttemptResultResponse(
        String testCode,
        String testName,
        List<DimensionResultDto> dimensions,
        List<String> topDimensions,
        String pathwayRoute // null for tests that don't use routing (Temperament, I/E)
) {
    public record DimensionResultDto(String dimension, int rawScore, int maxPossible, BigDecimal percentage) {
    }
}
