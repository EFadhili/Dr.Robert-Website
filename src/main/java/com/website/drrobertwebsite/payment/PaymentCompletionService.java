package com.website.drrobertwebsite.payment;

import com.website.drrobertwebsite.entity.TestAttempt;
import com.website.drrobertwebsite.service.EmailMailerService;
import com.website.drrobertwebsite.service.TestAttemptService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.NoSuchElementException;

@Service
public class PaymentCompletionService {

    private static final Logger log = LoggerFactory.getLogger(PaymentCompletionService.class);

    private final PaymentTransactionRepository repo;
    private final TestAttemptService testAttemptService;
    private final EmailMailerService emailMailerService;

    public PaymentCompletionService(PaymentTransactionRepository repo,
                                    TestAttemptService testAttemptService,
                                    EmailMailerService emailMailerService) {
        this.repo = repo;
        this.testAttemptService = testAttemptService;
        this.emailMailerService = emailMailerService;
    }

    @Transactional
    public CompletionOutcome complete(String paymentReference,
                                      String mpesaReceipt,
                                      String paypalCaptureId) {

        PaymentTransaction tx = repo.findByPaymentReference(paymentReference)
                .orElseThrow(() -> new NoSuchElementException(
                        "No payment found for reference " + paymentReference));

        if (tx.getStatus() == PaymentStatus.COMPLETED) {
            log.info("Payment {} already completed; returning existing token", paymentReference);
            return new CompletionOutcome(
                    tx.getBundleToken() != null
                            ? "/bundle/" + tx.getBundleToken()
                            : (tx.getAccessToken() != null
                            ? "/test/" + tx.getAccessToken()
                            : "/donation/thank-you"));
        }

        if (tx.getStatus() != PaymentStatus.PENDING) {
            throw new IllegalStateException(
                    "Cannot complete payment " + paymentReference + " in state " + tx.getStatus());
        }

        tx.setStatus(PaymentStatus.COMPLETED);
        tx.setCompletedAt(Instant.now());
        if (mpesaReceipt != null) tx.setMpesaReceiptNumber(mpesaReceipt);
        if (paypalCaptureId != null) tx.setPaypalCaptureId(paypalCaptureId);

        String redirectPath = (tx.getPaymentType() == PaymentType.ASSESSMENT)
                ? completeAssessment(tx)
                : completeDonation(tx);

        repo.save(tx);
        log.info("Payment {} completed as {}. Redirect: {}",
                paymentReference, tx.getPaymentType(), redirectPath);
        return new CompletionOutcome(redirectPath);
    }

    private String completeAssessment(PaymentTransaction tx) {
        String target = tx.getTargetReference();

        if ("BUNDLE".equalsIgnoreCase(target)) {
            String bundleToken = testAttemptService.createBundle(
                    tx.getUserName(), tx.getUserEmail(), tx.getUserPhone(),
                    tx.getPaymentReference());
            tx.setBundleToken(bundleToken);
            tx.setAccessToken(bundleToken);

            emailMailerService.sendBundleAccessLinkEmail(
                    bundleToken, tx.getUserName(), tx.getUserEmail());

            return "/bundle/" + bundleToken;
        }

        TestAttempt attempt = testAttemptService.createAttempt(
                target, tx.getUserName(), tx.getUserEmail(), tx.getUserPhone(),
                tx.getPaymentReference());
        tx.setAccessToken(attempt.getAccessToken());

        emailMailerService.sendAccessLinkEmail(attempt, target);

        return "/test/" + attempt.getAccessToken();
    }

    private String completeDonation(PaymentTransaction tx) {
        String fundDisplay = switch (tx.getTargetReference()) {
            case "STUDENT"   -> "Student Interventions & Holiday Coaching";
            case "ORPHANAGE" -> "Orphanage & Family Care";
            case "MATERIAL"  -> "Material & Training Support";
            case "ENDOWMENT" -> "Institutional Foundations (Endowment & Clinics)";
            default          -> "Talent GPS Support Fund";
        };

        emailMailerService.sendDonationThankYou(tx, fundDisplay);

        log.info("Donation completed. ref={} target={}",
                tx.getPaymentReference(), tx.getTargetReference());
        return "/donation/thank-you";
    }

    public record CompletionOutcome(String redirectPath) { }
}