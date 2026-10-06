package com.website.drrobertwebsite.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = PhoneValidator.class)
@Documented
public @interface ValidPhone {
    String message() default "Please enter a valid phone number in international format, e.g. +254712345678.";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}