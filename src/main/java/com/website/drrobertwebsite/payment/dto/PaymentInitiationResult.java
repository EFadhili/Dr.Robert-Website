package com.website.drrobertwebsite.payment.dto;

import com.website.drrobertwebsite.payment.PaymentGateway;

public record PaymentInitiationResult(
        String paymentReference,
        PaymentGateway gateway,
        String message,
        String redirectUrl,        // non-null for PayPal; null for M-Pesa
        String gatewayReference
) { }