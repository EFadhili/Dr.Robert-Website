package com.website.drrobertwebsite.payment.dto;

import com.website.drrobertwebsite.payment.PaymentGateway;
import com.website.drrobertwebsite.payment.PaymentType;
import com.website.drrobertwebsite.validation.ValidPhone;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record PaymentInitiationDTO(

        @NotBlank(message = "Please provide your full name.")
        @Size(max = 160)
        String userName,

        @NotBlank(message = "Please provide your email address.")
        @Email(message = "Please enter a valid email address.")
        @Size(max = 200)
        String userEmail,

        @NotBlank(message = "Please provide your phone number.")
        @ValidPhone
        String userPhone,

        @NotNull(message = "Amount is required.")
        @DecimalMin(value = "1.00", message = "Amount must be at least 1.")
        BigDecimal amount,

        @NotNull(message = "Payment gateway is required.")
        PaymentGateway paymentGateway,

        @NotNull(message = "Payment type is required.")
        PaymentType paymentType,

        @NotBlank(message = "Target reference is required.")
        @Size(max = 100)
        String targetReference
) { }