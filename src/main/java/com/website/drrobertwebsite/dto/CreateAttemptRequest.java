package com.website.drrobertwebsite.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Expected to be called by the payments module ONLY after a successful M-Pesa confirmation --
 * this endpoint does not itself verify payment. {@code paymentReference} should be the
 * confirmed M-Pesa transaction/checkout ID, kept for audit and support lookups.
 */
public record CreateAttemptRequest(
        @NotBlank String testCode,
        @NotBlank String takerName,
        @Email @NotBlank String takerEmail,
        @NotBlank String takerPhone,
        @NotBlank String paymentReference
) {
}
