package com.website.drrobertwebsite.payment;

import com.website.drrobertwebsite.entity.AssessmentTest;
import com.website.drrobertwebsite.payment.dto.PaymentInitiationDTO;
import com.website.drrobertwebsite.payment.dto.PaymentInitiationResult;
import com.website.drrobertwebsite.repository.AssessmentTestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.NoSuchElementException;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter REF_FMT =
            DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneId.of("Africa/Nairobi"));
    private static final String BUNDLE_CODE = "BUNDLE";
    private static final BigDecimal BUNDLE_PRICE = new BigDecimal("1700");

    private final PaymentTransactionRepository repo;
    private final AssessmentTestRepository assessmentTestRepository;
    private final MpesaProcessorService mpesa;
    private final PaypalProcessorService paypal;
    private final PaymentProperties props;
    private static final java.math.BigDecimal KES_PER_USD = new java.math.BigDecimal("130");

    public PaymentService(PaymentTransactionRepository repo,
                          AssessmentTestRepository assessmentTestRepository,
                          MpesaProcessorService mpesa,
                          PaypalProcessorService paypal,
                          PaymentProperties props) {
        this.repo = repo;
        this.assessmentTestRepository = assessmentTestRepository;
        this.mpesa = mpesa;
        this.paypal = paypal;
        this.props = props;
    }

    @Transactional
    public PaymentInitiationResult initiate(PaymentInitiationDTO request) {

        // Never trust the client's amount. Re-derive it from the database
        // (assessments) or accept it as free-form (donations).
        BigDecimal authoritative = resolveAuthoritativePrice(
                request.paymentType(), request.targetReference());

        if (authoritative != null
                && request.amount().compareTo(authoritative) != 0) {
            throw new IllegalArgumentException(
                    "Amount mismatch. Expected " + authoritative
                            + ", received " + request.amount());
        }

        PaymentTransaction tx = new PaymentTransaction(
                generateReference(),
                request.paymentGateway(),
                request.paymentType(),
                request.targetReference(),
                request.userName(),
                request.userEmail(),
                request.userPhone(),
                request.amount(),
                "KES");

        tx = repo.save(tx);
        log.info("Payment transaction created. ref={} gateway={} type={} target={}",
                tx.getPaymentReference(), tx.getPaymentGateway(),
                tx.getPaymentType(), tx.getTargetReference());

        try {
            if (request.paymentGateway() == PaymentGateway.MPESA) {
                return initiateMpesa(tx, request);
            } else {
                return initiatePaypal(tx, request);
            }
        } catch (Exception e) {
            tx.setStatus(PaymentStatus.FAILED);
            tx.setFailureReason(truncate(e.getMessage(), 500));
            repo.save(tx);
            log.error("Payment initiation failed. ref={}: {}",
                    tx.getPaymentReference(), e.getMessage(), e);
            throw e;
        }
    }

    private PaymentInitiationResult initiateMpesa(PaymentTransaction tx,
                                                  PaymentInitiationDTO request) {
        String checkoutId = mpesa.initiateStkPush(tx, request);
        tx.setGatewayReference(checkoutId);
        repo.save(tx);

        return new PaymentInitiationResult(
                tx.getPaymentReference(),
                PaymentGateway.MPESA,
                "STK push sent. Enter your M-Pesa PIN to complete.",
                null,
                checkoutId);
    }

    private PaymentInitiationResult initiatePaypal(PaymentTransaction tx,
                                                   PaymentInitiationDTO request) {

        // PayPal does not support KES. Convert to USD.
        java.math.BigDecimal usdAmount = request.amount()
                .divide(KES_PER_USD, 2, java.math.RoundingMode.HALF_UP);

        // Create a DTO with the USD amount for the PayPal call only.
        PaymentInitiationDTO paypalRequest = new PaymentInitiationDTO(
                request.userName(),
                request.userEmail(),
                request.userPhone(),
                usdAmount,
                request.paymentGateway(),
                request.paymentType(),
                request.targetReference());

        String orderId = paypal.createOrder(tx, paypalRequest);
        tx.setGatewayReference(orderId);
        repo.save(tx);

        String approvalUrl = resolvePaypalApprovalBase() + "/checkoutnow?token=" + orderId;

        return new PaymentInitiationResult(
                tx.getPaymentReference(),
                PaymentGateway.PAYPAL,
                "Redirecting to PayPal…",
                approvalUrl,
                orderId);
    }

    /**
     * PayPal exposes two URL families:
     *   - API:    api-m.sandbox.paypal.com  or  api-m.paypal.com
     *   - Web UI: www.sandbox.paypal.com    or  www.paypal.com
     * We derive the UI host from the API host so the config only needs one value.
     */
    private String resolvePaypalApprovalBase() {
        String apiBase = props.getPaypal().getBaseUrl();
        if (apiBase.contains("sandbox")) {
            return "https://www.sandbox.paypal.com";
        }
        return "https://www.paypal.com";
    }

    private BigDecimal resolveAuthoritativePrice(PaymentType type, String target) {
        // Donations are user-chosen amounts — no server-side check.
        if (type == PaymentType.DONATION) {
            return null;
        }
        if (BUNDLE_CODE.equalsIgnoreCase(target)) {
            return BUNDLE_PRICE;
        }
        return assessmentTestRepository.findByTestCode(target)
                .map(AssessmentTest::getPriceKes)
                .orElseThrow(() -> new NoSuchElementException(
                        "Unknown test: " + target));
    }

    @Transactional(readOnly = true)
    public PaymentTransaction findByReference(String reference) {
        return repo.findByPaymentReference(reference)
                .orElseThrow(() -> new NoSuchElementException(
                        "No payment found for reference " + reference));
    }

    private String generateReference() {
        return String.format("PAY-%s-%06d",
                REF_FMT.format(Instant.now()), RANDOM.nextInt(1_000_000));
    }

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}