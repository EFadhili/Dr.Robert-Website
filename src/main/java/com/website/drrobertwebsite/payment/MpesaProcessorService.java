package com.website.drrobertwebsite.payment;

import com.website.drrobertwebsite.payment.dto.PaymentInitiationDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class MpesaProcessorService {

    private static final Logger log = LoggerFactory.getLogger(MpesaProcessorService.class);
    private static final DateTimeFormatter TS_FMT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(ZoneId.of("Africa/Nairobi"));

    private final PaymentProperties props;
    private final RestClient http;

    private volatile String cachedToken;
    private volatile Instant tokenExpiresAt = Instant.EPOCH;

    public MpesaProcessorService(PaymentProperties props) {
        this.props = props;
        this.http = RestClient.builder().build();
    }

    public synchronized String getAccessToken() {
        if (cachedToken != null && Instant.now().isBefore(tokenExpiresAt.minusSeconds(60))) {
            return cachedToken;
        }

        String basic = Base64.getEncoder().encodeToString(
                (props.getMpesa().getConsumerKey() + ":" + props.getMpesa().getConsumerSecret())
                        .getBytes(StandardCharsets.UTF_8));

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> body = http.get()
                    .uri(props.getMpesa().getBaseUrl()
                            + "/oauth/v1/generate?grant_type=client_credentials")
                    .header("Authorization", "Basic " + basic)
                    .retrieve()
                    .body(Map.class);

            if (body == null || body.get("access_token") == null) {
                throw new IllegalStateException("M-Pesa OAuth returned no access_token");
            }

            cachedToken = (String) body.get("access_token");

            // Safaricom returns expires_in as a String ("3599"), not a Number.
            // PayPal returns it as a Number. Handle both.
            long expiresIn = parseLong(body.getOrDefault("expires_in", "3600"), 3600L);
            tokenExpiresAt = Instant.now().plusSeconds(expiresIn);

            log.info("M-Pesa access token acquired (expires in {}s)", expiresIn);
            return cachedToken;
        } catch (Exception e) {
            log.error("Failed to fetch M-Pesa access token: {}", e.getMessage(), e);
            throw new IllegalStateException("Could not authenticate with M-Pesa", e);
        }
    }

    public String initiateStkPush(PaymentTransaction tx, PaymentInitiationDTO request) {
        String timestamp = TS_FMT.format(Instant.now());
        String password = Base64.getEncoder().encodeToString(
                (props.getMpesa().getShortcode()
                        + props.getMpesa().getPasskey()
                        + timestamp).getBytes(StandardCharsets.UTF_8));

        String msisdn = request.userPhone().startsWith("+")
                ? request.userPhone().substring(1)
                : request.userPhone();

        String accountRef = request.paymentType() == PaymentType.ASSESSMENT
                ? "Assess-" + request.targetReference()
                : "Donate-" + request.targetReference();

        String desc = request.paymentType() == PaymentType.ASSESSMENT
                ? "Talent GPS Assessment"
                : "Talent GPS Donation";

        int amountInt = request.amount().setScale(0, RoundingMode.HALF_UP).intValue();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("BusinessShortCode", props.getMpesa().getShortcode());
        payload.put("Password", password);
        payload.put("Timestamp", timestamp);
        payload.put("TransactionType", "CustomerPayBillOnline");
        payload.put("Amount", amountInt);
        payload.put("PartyA", msisdn);
        payload.put("PartyB", props.getMpesa().getShortcode());
        payload.put("PhoneNumber", msisdn);
        payload.put("CallBackURL", props.getMpesa().getCallbackUrl());
        payload.put("AccountReference", truncate(accountRef, 12));
        payload.put("TransactionDesc", truncate(desc, 60));

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = http.post()
                    .uri(props.getMpesa().getBaseUrl() + "/mpesa/stkpush/v1/processrequest")
                    .header("Authorization", "Bearer " + getAccessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            if (response == null) throw new IllegalStateException("Empty STK push response");

            String checkoutId = (String) response.get("CheckoutRequestID");
            String responseCode = String.valueOf(response.get("ResponseCode"));

            if (!"0".equals(responseCode) || checkoutId == null) {
                String errMsg = String.valueOf(response.getOrDefault("ResponseDescription",
                        "STK push rejected"));
                throw new IllegalStateException("M-Pesa STK push failed: " + errMsg);
            }

            log.info("M-Pesa STK push dispatched. ref={} checkout={}",
                    tx.getPaymentReference(), checkoutId);
            return checkoutId;

        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            log.error("M-Pesa STK push error for {}: {}",
                    tx.getPaymentReference(), e.getMessage(), e);
            throw new IllegalStateException("Could not send M-Pesa prompt", e);
        }
    }

    private String truncate(String s, int max) {
        return s == null ? null : (s.length() <= max ? s : s.substring(0, max));
    }

    /**
     * Safaricom returns expires_in as a String; PayPal returns it as a Number.
     * This helper accepts either and falls back to a default on malformed input.
     */
    private long parseLong(Object value, long fallback) {
        if (value == null) return fallback;
        if (value instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            log.warn("Could not parse '{}' as long; using fallback {}", value, fallback);
            return fallback;
        }
    }
}