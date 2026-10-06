package com.website.drrobertwebsite.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BundlePurchaseRequest(
        @NotBlank @Size(max = 120) String takerName,
        @NotBlank @Email @Size(max = 160) String takerEmail,
        @NotBlank @Pattern(regexp = "^254\\d{9}$") String takerPhone
) {
}