package com.website.drrobertwebsite.dto;

import java.util.List;

public record TestTakingSessionDto(
        String testCode,
        String testName,
        String description,
        String instructionText,
        int scaleMinValue,
        int scaleMaxValue,
        List<ScaleOptionDto> scaleOptions,     // populated for Likert tests; empty for reasoning
        List<QuestionDto> questions
) {

    /** Shared radio scale for Likert-style tests (No/Maybe/Yes, or 1–5, etc.). */
    public record ScaleOptionDto(int value, String label) { }


    public record OptionDto(String id, String contentType, String content) { }

    /**
     * One question as delivered to the browser.
     * <p>
     * For Likert-style tests: promptType, optionType, and options are all null/empty,
     * and promptContent carries the plain prompt text.
     * <p>
     * For reasoning tests: promptType is "image" or "text", promptContent holds the
     * prompt SVG markup or prompt text accordingly, and options carries the six
     * answer choices (each with its own image or text content).
     */
    public record QuestionDto(
            String id,
            int order,
            String promptType,
            String promptContent,
            String optionType,
            int optionCount,
            List<OptionDto> options
    ){}
}