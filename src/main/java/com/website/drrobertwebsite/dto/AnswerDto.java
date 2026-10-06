package com.website.drrobertwebsite.dto;

import jakarta.validation.constraints.NotBlank;

public record AnswerDto(@NotBlank String questionId, int value) {
}
