package com.website.drrobertwebsite.seed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.List;

/**
 * Deserialization target for the seed JSON files (career_riasec_hybrid_seed.json,
 * temperament_seed.json, ipip_extraversion_seed.json, reasoning_test_items.json).
 * Field names match the JSON keys exactly.
 * <p>
 * QuestionDto.svg and QuestionDto.optionTexts are now LEGACY -- they matched an earlier draft
 * of the reasoning test's JSON, before every option (not just text ones) became its own
 * separately-clickable element. The current reasoning_test_items.json no longer has a
 * question-level "svg" key or a flat "optionTexts" list; it has promptType/promptSvg/promptText
 * plus an "options" array of {id, svg, text} objects, added below. Left in place rather than
 * removed since they're harmless (Jackson just leaves them null against the current JSON) and
 * removing them isn't necessary to fix the bug.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SeedFileDto(
        String testCode,
        String testName,
        String description,
        String instructionText,
        ResponseScaleDto responseScale,          // nullable -- absent for binary/reasoning tests
        List<String> dimensions,
        String scoringStrategy,
        List<PathwayRouteDto> pathwayRoutingGuide,
        List<QuestionDto> questions
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ResponseScaleDto(String type, List<Integer> values, List<String> labels) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PathwayRouteDto(List<String> topDimensions, String route) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record QuestionDto(
            int order,
            String prompt,
            String dimension,
            Boolean reverseScored,

            // --- LEGACY reasoning-test fields, superseded by the ones below. Kept harmlessly. ---
            String svg,
            List<String> optionTexts,

            // --- CURRENT reasoning-test fields (all nullable for dimensional tests) ---
            String promptType,              // "image" or "text"
            String promptSvg,               // populated when promptType = "image"
            String promptText,              // populated when promptType = "text"
            String optionType,              // "image" or "text", mirrors promptType
            List<OptionDto> options,        // the 6 answer choices -- THIS was never being read
            Integer correctOptionIndex,
            String correctOptionId,
            Integer optionCount,
            String category,
            String difficulty,
            Integer difficultyTier,
            String domain
    ) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OptionDto(String id, String svg, String text) { }

    public static BigDecimal defaultPrice() {
        return BigDecimal.valueOf(200);
    }
}
