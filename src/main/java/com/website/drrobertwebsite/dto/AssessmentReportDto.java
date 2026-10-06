package com.website.drrobertwebsite.dto;

public record AssessmentReportDto(
        String testCode,
        String testName,
        String hollandCode,             // e.g. "R-I-A" (only for Career)
        String dominantTemperament,     // e.g. "Sanguine" (only for Temperament)
        String assignedPathwayStream,   // e.g. "STEM / Engineering / IT"
        java.util.List<AttemptResultResponse.DimensionResultDto> dimensions,
        java.util.List<String> topDimensions
) { }