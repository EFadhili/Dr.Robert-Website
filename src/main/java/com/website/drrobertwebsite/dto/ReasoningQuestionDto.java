package com.website.drrobertwebsite.dto;

import com.website.drrobertwebsite.entity.Question;

import java.util.List;

/**
 * What the frontend receives for one reasoning-test question. Deliberately does NOT include
 * correctOptionIndex, correctOptionId, category, domain, or difficultyTier -- those are either
 * the answer key itself or internal metadata that could let a motivated test-taker infer
 * structure about the test. Compare against Question's full field list: everything not
 * mapped here is intentionally withheld.
 */
public record ReasoningQuestionDto(
        String id,
        int order,
        String promptType,
        String prompt,           // promptSvg OR promptText, whichever is populated
        String optionType,
        List<OptionDeliveryDto> options
) {
    public record OptionDeliveryDto(String id, String content) {  // option's svg OR text
    }

    public static ReasoningQuestionDto from(Question q) {
        String promptContent = "image".equals(q.getPromptType()) ? q.getPromptSvg() : q.getPromptText();

        List<OptionDeliveryDto> optionDtos = q.getOptions().stream()
                .map(opt -> new OptionDeliveryDto(
                        opt.getOptionLetter(),
                        "image".equals(opt.getContentType()) ? opt.getSvgContent() : opt.getTextContent()))
                .toList();

        return new ReasoningQuestionDto(
                q.getId(), q.getItemOrder(), q.getPromptType(), promptContent,
                q.getOptionType(), optionDtos);
    }
}