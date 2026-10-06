package com.website.drrobertwebsite.payment;

import com.website.drrobertwebsite.payment.PaymentCompletionService.CompletionOutcome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/payment/callback/mpesa")
public class MpesaWebhookController {

    private static final Logger log = LoggerFactory.getLogger(MpesaWebhookController.class);

    private final PaymentTransactionRepository repo;
    private final PaymentCompletionService completionService;

    public MpesaWebhookController(PaymentTransactionRepository repo,
                                  PaymentCompletionService completionService) {
        this.repo = repo;
        this.completionService = completionService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> handleCallback(@RequestBody Map<String, Object> body) {
        log.info("M-Pesa callback received: {}", body);

        try {
            Map<String, Object> stkCallback = extract(body);
            if (stkCallback == null) return ack("Malformed callback body");

            String checkoutId = (String) stkCallback.get("CheckoutRequestID");
            Number resultCode = (Number) stkCallback.get("ResultCode");

            if (checkoutId == null || resultCode == null)
                return ack("Missing CheckoutRequestID or ResultCode");

            PaymentTransaction tx = repo.findByGatewayReference(checkoutId).orElse(null);
            if (tx == null) {
                log.warn("Callback for unknown CheckoutRequestID: {}", checkoutId);
                return ack("Unknown transaction");
            }

            if (resultCode.intValue() != 0) {
                tx.setStatus(PaymentStatus.FAILED);
                tx.setFailureReason(String.valueOf(stkCallback.get("ResultDesc")));
                repo.save(tx);
                log.info("Payment {} failed: {}", tx.getPaymentReference(), tx.getFailureReason());
                return ack("Failure recorded");
            }

            String receiptNumber = extractReceipt(stkCallback);
            CompletionOutcome outcome = completionService.complete(
                    tx.getPaymentReference(), receiptNumber, null);

            log.info("M-Pesa payment {} completed. Redirect: {}",
                    tx.getPaymentReference(), outcome.redirectPath());

            return ResponseEntity.ok(Map.of("ResultCode", 0, "ResultDesc", "Accepted"));

        } catch (Exception e) {
            log.error("M-Pesa callback processing error: {}", e.getMessage(), e);
            return ack("Processing error, logged");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> extract(Map<String, Object> body) {
        Object stk = body.get("Body");
        if (!(stk instanceof Map)) return null;
        Object cb = ((Map<String, Object>) stk).get("stkCallback");
        return cb instanceof Map ? (Map<String, Object>) cb : null;
    }

    @SuppressWarnings("unchecked")
    private String extractReceipt(Map<String, Object> stkCallback) {
        try {
            Map<String, Object> meta = (Map<String, Object>) stkCallback.get("CallbackMetadata");
            if (meta == null) return null;
            List<Map<String, Object>> items = (List<Map<String, Object>>) meta.get("Item");
            for (Map<String, Object> item : items) {
                if ("MpesaReceiptNumber".equals(item.get("Name")))
                    return String.valueOf(item.get("Value"));
            }
        } catch (Exception e) {
            log.warn("Could not parse M-Pesa receipt: {}", e.getMessage());
        }
        return null;
    }

    private ResponseEntity<Map<String, Object>> ack(String msg) {
        return ResponseEntity.ok(Map.of(
                "ResultCode", 0,
                "ResultDesc", "Accepted: " + msg));
    }
}