package com.website.drrobertwebsite.payment;

import com.website.drrobertwebsite.payment.PaymentCompletionService.CompletionOutcome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PaypalReturnController {

    private static final Logger log = LoggerFactory.getLogger(PaypalReturnController.class);

    private final PaymentTransactionRepository repo;
    private final PaypalProcessorService paypal;
    private final PaymentCompletionService completionService;

    public PaypalReturnController(PaymentTransactionRepository repo,
                                  PaypalProcessorService paypal,
                                  PaymentCompletionService completionService) {
        this.repo = repo;
        this.paypal = paypal;
        this.completionService = completionService;
    }

    @GetMapping("/api/v1/payment/paypal/return")
    public String onReturn(@RequestParam("token") String orderId) {
        log.info("PayPal return received for order {}", orderId);

        PaymentTransaction tx = repo.findByGatewayReference(orderId).orElse(null);
        if (tx == null) {
            log.warn("PayPal return for unknown order {}", orderId);
            return "redirect:/checkout?error=unknown_order";
        }

        try {
            PaypalProcessorService.PaypalCaptureResult result = paypal.captureOrder(orderId);

            if (!"COMPLETED".equals(result.status())) {
                tx.setStatus(PaymentStatus.FAILED);
                tx.setFailureReason("PayPal capture status: " + result.status());
                repo.save(tx);
                return "redirect:/checkout?error=payment_not_completed";
            }

            CompletionOutcome outcome = completionService.complete(
                    tx.getPaymentReference(), null, result.captureId());

            return "redirect:" + outcome.redirectPath();

        } catch (Exception e) {
            log.error("PayPal return processing failed for order {}: {}",
                    orderId, e.getMessage(), e);
            tx.setStatus(PaymentStatus.FAILED);
            tx.setFailureReason(e.getMessage());
            repo.save(tx);
            return "redirect:/checkout?error=paypal_failure";
        }
    }

    @GetMapping("/api/v1/payment/paypal/cancel")
    public String onCancel(@RequestParam("token") String orderId) {
        log.info("PayPal cancellation for order {}", orderId);
        repo.findByGatewayReference(orderId).ifPresent(tx -> {
            tx.setStatus(PaymentStatus.CANCELLED);
            repo.save(tx);
        });
        return "redirect:/checkout?error=cancelled";
    }
}