package com.website.drrobertwebsite.dto;

/** {@code accessToken} is the value emailed/SMS'd to the test-taker as their private results link. */
public record CreateAttemptResponse(String attemptId, String accessToken, String redirectUrl) {
}
