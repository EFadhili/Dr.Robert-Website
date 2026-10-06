package com.website.drrobertwebsite.payment;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payment_transactions",
        indexes = {
                @Index(name = "idx_payment_ref", columnList = "payment_reference", unique = true),
                @Index(name = "idx_gateway_ref", columnList = "gateway_reference")
        })
@Getter
@Setter
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    /** Human-readable internal reference, e.g. PAY-2026-000123. Unique. */
    @Column(name = "payment_reference", nullable = false, unique = true)
    private String paymentReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_gateway", nullable = false)
    private PaymentGateway paymentGateway;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_type", nullable = false)
    private PaymentType paymentType;

    /** ASSESSMENT: testCode such as TEMPERAMENT_CBE_ORIGINAL_24 or BUNDLE.
     *  DONATION: fund code such as ENDOWMENT, ORPHANS, CLINIC. */
    @Column(name = "target_reference", nullable = false)
    private String targetReference;

    @Column(name = "user_name", nullable = false, length = 160)
    private String userName;

    @Column(name = "user_email", nullable = false, length = 200)
    private String userEmail;

    @Column(name = "user_phone", nullable = false, length = 20)
    private String userPhone;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false)
    private PaymentStatus status = PaymentStatus.PENDING;

    /** CheckoutRequestID for M-Pesa, Order ID for PayPal. */
    @Column(name = "gateway_reference", length = 100)
    private String gatewayReference;

    @Column(name = "mpesa_receipt_number", length = 40)
    private String mpesaReceiptNumber;

    @Column(name = "paypal_capture_id", length = 100)
    private String paypalCaptureId;

    /** Populated on ASSESSMENT success — single-test token or bundle token. */
    @Column(name = "access_token", length = 100)
    private String accessToken;

    @Column(name = "bundle_token", length = 100)
    private String bundleToken;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "completed_at")
    private Instant completedAt;

    protected PaymentTransaction() { }

    public PaymentTransaction(String paymentReference,
                              PaymentGateway gateway,
                              PaymentType type,
                              String targetReference,
                              String userName,
                              String userEmail,
                              String userPhone,
                              BigDecimal amount,
                              String currency) {
        this.paymentReference = paymentReference;
        this.paymentGateway = gateway;
        this.paymentType = type;
        this.targetReference = targetReference;
        this.userName = userName;
        this.userEmail = userEmail;
        this.userPhone = userPhone;
        this.amount = amount;
        this.currency = currency;
    }
}