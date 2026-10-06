package com.website.drrobertwebsite.payment;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "payment")
@Getter
@Setter
public class PaymentProperties {

    private Mpesa mpesa = new Mpesa();
    private Paypal paypal = new Paypal();

    @Getter
    @Setter
    public static class Mpesa {
        private String baseUrl = "https://sandbox.safaricom.co.ke";
        private String consumerKey;
        private String consumerSecret;
        private String shortcode;
        private String passkey;
        private String callbackUrl;
    }

    @Getter
    @Setter
    public static class Paypal {
        private String baseUrl = "https://api-m.sandbox.paypal.com";
        private String clientId;
        private String clientSecret;
        private String returnUrl;
        private String cancelUrl;
        private String currency = "KES";
    }
}