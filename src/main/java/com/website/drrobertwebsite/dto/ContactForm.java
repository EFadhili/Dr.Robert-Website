package com.website.drrobertwebsite.dto;

import com.website.drrobertwebsite.validation.ValidPhone;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ContactForm {

    @NotBlank(message = "Please select an intent category.")
    private String intent;

    @NotBlank(message = "Please provide your full name.")
    @Size(max = 120, message = "Name must be under 120 characters.")
    private String fullName;

    @NotBlank(message = "Please provide your email address.")
    @Email(message = "Please enter a valid email address.")
    @Size(max = 160, message = "Email must be under 160 characters.")
    private String email;

    // Optional on the contact form; if entered, must be E.164.
    @ValidPhone
    private String phone;

    @NotBlank(message = "Please describe the purpose of your appointment.")
    @Size(min = 10, max = 5000,
            message = "Message must be between 10 and 5000 characters.")
    private String message;
}