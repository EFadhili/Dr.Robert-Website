package com.website.drrobertwebsite.payment;

import com.website.drrobertwebsite.payment.dto.PaymentInitiationDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

@Service
public class PaypalProcessorService {

    private static final Logger log = LoggerFactory.getLogger(PaypalProcessorService.class);

    private final PaymentProperties props;
    private final RestClient http;

    private volatile String cachedToken;
    private volatile Instant tokenExpiresAt = Instant.EPOCH;

    public PaypalProcessorService(PaymentProperties props) {
        this.props = props;
        this.http = RestClient.builder().build();
    }

    public synchronized String getAccessToken() {
        if (cachedToken != null && Instant.now().isBefore(tokenExpiresAt.minusSeconds(60))) {
            return cachedToken;
        }

        String basic = Base64.getEncoder().encodeToString(
                (props.getPaypal().getClientId() + ":" + props.getPaypal().getClientSecret())
                        .getBytes(StandardCharsets.UTF_8));

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> body = http.post()
                    .uri(props.getPaypal().getBaseUrl() + "/v1/oauth2/token")
                    .header("Authorization", "Basic " + basic)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);

            if (body == null || body.get("access_token") == null) {
                throw new IllegalStateException("PayPal OAuth returned no access_token");
            }

            cachedToken = (String) body.get("access_token");
            Number expiresIn = (Number) body.getOrDefault("expires_in", 32400);
            tokenExpiresAt = Instant.now().plusSeconds(expiresIn.longValue());
            log.info("PayPal access token acquired (expires in {}s)", expiresIn);
            return cachedToken;
        } catch (Exception e) {
            log.error("Failed to fetch PayPal access token: {}", e.getMessage(), e);
            throw new IllegalStateException("Could not authenticate with PayPal", e);
        }
    }

    public String createOrder(PaymentTransaction tx, PaymentInitiationDTO request) {
        String amount = request.amount().setScale(2, RoundingMode.HALF_UP).toPlainString();

        Map<String, Object> unit = new LinkedHashMap<>();
        unit.put("reference_id", request.targetReference());
        unit.put("description", describe(request));
        unit.put("amount", Map.of(
                "currency_code", props.getPaypal().getCurrency(),
                "value", amount
        ));

        Map<String, Object> context = new LinkedHashMap<>();
        context.put("brand_name", "The Talent GPS");
        context.put("landing_page", "LOGIN");
        context.put("user_action", "PAY_NOW");
        context.put("return_url", props.getPaypal().getReturnUrl());
        context.put("cancel_url", props.getPaypal().getCancelUrl());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("intent", "CAPTURE");
        payload.put("purchase_units", List.of(unit));
        payload.put("application_context", context);

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = http.post()
                    .uri(props.getPaypal().getBaseUrl() + "/v2/checkout/orders")
                    .header("Authorization", "Bearer " + getAccessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            if (response == null || response.get("id") == null) {
                throw new IllegalStateException("PayPal order creation returned no id");
            }

            String orderId = (String) response.get("id");
            log.info("PayPal order created. ref={} order={}",
                    tx.getPaymentReference(), orderId);
            return orderId;

        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            log.error("PayPal order creation error for {}: {}",
                    tx.getPaymentReference(), e.getMessage(), e);
            throw new IllegalStateException("Could not create PayPal order", e);
        }
    }

    public PaypalCaptureResult captureOrder(String orderId) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = http.post()
                    .uri(props.getPaypal().getBaseUrl() + "/v2/checkout/orders/" + orderId + "/capture")
                    .header("Authorization", "Bearer " + getAccessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(Map.class);

            if (response == null) throw new IllegalStateException("Empty capture response");

            String status = (String) response.get("status");
            String captureId = extractCaptureId(response);

            log.info("PayPal capture completed. order={} status={} capture={}",
                    orderId, status, captureId);

            return new PaypalCaptureResult(status, captureId, response);

        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            log.error("PayPal capture error for order {}: {}", orderId, e.getMessage(), e);
            throw new IllegalStateException("Could not capture PayPal order", e);
        }
    }

    @SuppressWarnings("unchecked")
    private String extractCaptureId(Map<String, Object> response) {
        try {
            List<Map<String, Object>> units =
                    (List<Map<String, Object>>) response.get("purchase_units");
            if (units == null || units.isEmpty()) return null;
            Map<String, Object> payments =
                    (Map<String, Object>) units.get(0).get("payments");
            if (payments == null) return null;
            List<Map<String, Object>> captures =
                    (List<Map<String, Object>>) payments.get("captures");
            if (captures == null || captures.isEmpty()) return null;
            return (String) captures.get(0).get("id");
        } catch (Exception e) {
            log.warn("Could not extract PayPal capture ID: {}", e.getMessage());
            return null;
        }
    }

    private String describe(PaymentInitiationDTO request) {
        return switch (request.paymentType()) {
            case ASSESSMENT -> "Talent GPS Assessment — " + request.targetReference();
            case DONATION   -> "Talent GPS Donation — " + request.targetReference();
        };
    }

    public record PaypalCaptureResult(String status, String captureId, Map<String, Object> raw) { }
}