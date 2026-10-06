package com.website.drrobertwebsite.payment;

import com.website.drrobertwebsite.payment.dto.PaymentInitiationDTO;
import com.website.drrobertwebsite.payment.dto.PaymentInitiationResult;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/v1/payment")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/initiate")
    public ResponseEntity<PaymentInitiationResult> initiate(
            @Valid @RequestBody PaymentInitiationDTO request) {
        return ResponseEntity.ok(paymentService.initiate(request));
    }

    @GetMapping("/status/{reference}")
    public ResponseEntity<PaymentStatusView> status(@PathVariable String reference) {
        try {
            PaymentTransaction tx = paymentService.findByReference(reference);
            return ResponseEntity.ok(new PaymentStatusView(
                    tx.getPaymentReference(),
                    tx.getStatus(),
                    tx.getAccessToken(),
                    tx.getBundleToken(),
                    tx.getFailureReason()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }

    public record PaymentStatusView(String reference,
                                    PaymentStatus status,
                                    String accessToken,
                                    String bundleToken,
                                    String failureReason) { }
}