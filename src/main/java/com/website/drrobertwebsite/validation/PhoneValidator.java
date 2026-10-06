package com.website.drrobertwebsite.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

/**
 * Enforces strict E.164: a leading "+", a non-zero first digit,
 * then 1–14 more digits. Total body length between 2 and 15 digits.
 * <p>
 * No normalization happens here. If a user types "0712345678", it is
 * rejected — the field must already be in the format the client expects
 * to store. That is deliberate: normalization rules vary by country and
 * silently rewriting a number risks masking a typo.
 */
public class PhoneValidator implements ConstraintValidator<ValidPhone, String> {

    private static final Pattern E164 = Pattern.compile("^\\+[1-9]\\d{1,14}$");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            // Null is allowed here; use @NotBlank at the field level when
            // the field is mandatory.
            return true;
        }
        return E164.matcher(value.trim()).matches();
    }
}