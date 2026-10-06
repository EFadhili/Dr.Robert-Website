package com.website.drrobertwebsite.entity;

/**
 * Lifecycle of a single test attempt. Per the agreed payment flow, an attempt row is only
 * ever created AFTER a successful M-Pesa confirmation (there is no PENDING_PAYMENT state
 * here on purpose -- that belongs to the payments module, not this one), so every attempt
 * this module sees starts life PAID and is single-use.
 */
public enum AttemptStatus {
    PAID,
    IN_PROGRESS,
    SUBMITTED,
    EXPIRED
}
