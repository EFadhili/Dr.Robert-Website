package com.website.drrobertwebsite.payment.dto;

import com.website.drrobertwebsite.validation.ValidPhone;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CheckoutForm {

    @NotBlank
    private String testCode;

    @NotBlank(message = "Please provide your full name.")
    @Size(max = 160)
    private String takerName;

    @NotBlank(message = "Please provide your email address.")
    @Email(message = "Please enter a valid email address.")
    @Size(max = 200)
    private String takerEmail;

    @NotBlank(message = "Please provide your phone number.")
    @ValidPhone
    private String takerPhone;
}