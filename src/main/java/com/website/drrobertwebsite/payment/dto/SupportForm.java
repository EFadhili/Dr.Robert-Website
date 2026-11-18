package com.website.drrobertwebsite.payment.dto;

import com.website.drrobertwebsite.validation.ValidPhone;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class SupportForm {

    @NotBlank(message = "Please provide your full name.")
    @Size(max = 160)
    private String donorName;

    @NotBlank(message = "Please provide your email address.")
    @Email(message = "Please enter a valid email address.")
    @Size(max = 200)
    private String donorEmail;

    @NotBlank(message = "Please provide your phone number.")
    @ValidPhone
    private String donorPhone;

    @NotNull(message = "Please enter a donation amount.")
    @DecimalMin(value = "10.00", message = "Minimum donation is Ksh 10.")
    @DecimalMax(value = "10000000.00", message = "For donations above Ksh 10,000,000, please contact the office directly.")
    private BigDecimal amount;

    @NotBlank(message = "Please select a fund to support.")
    private String targetReference;
}