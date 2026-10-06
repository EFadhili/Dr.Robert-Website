package com.website.drrobertwebsite.payment;

import com.website.drrobertwebsite.entity.AssessmentTest;
import com.website.drrobertwebsite.payment.dto.CheckoutForm;
import com.website.drrobertwebsite.repository.AssessmentTestRepository;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.util.NoSuchElementException;

@Controller
public class PaymentPageController {

    private static final String BUNDLE = "BUNDLE";
    private static final BigDecimal BUNDLE_PRICE = new BigDecimal("1700");
    private static final String SESSION_KEY = "pendingPayment";

    private final AssessmentTestRepository assessmentTestRepository;

    public PaymentPageController(AssessmentTestRepository assessmentTestRepository) {
        this.assessmentTestRepository = assessmentTestRepository;
    }

    @PostMapping("/payment/prepare")
    public String prepare(@Valid CheckoutForm form,
                          BindingResult binding,
                          HttpSession session,
                          Model model) {

        if (binding.hasErrors()) {
            populateReceiptModel(form.getTestCode(), model);
            return "public/checkout";
        }

        PendingPayment pending = new PendingPayment(
                form.getTestCode(),
                form.getTakerName(),
                form.getTakerEmail(),
                form.getTakerPhone());

        session.setAttribute(SESSION_KEY, pending);
        return "redirect:/payment?test=" + form.getTestCode();
    }

    @GetMapping("/payment")
    public String paymentPage(@RequestParam("test") String testCode,
                              HttpSession session,
                              Model model) {

        PendingPayment pending = (PendingPayment) session.getAttribute(SESSION_KEY);
        if (pending == null || !pending.testCode().equalsIgnoreCase(testCode)) {
            return "redirect:/checkout?test=" + testCode;
        }

        populateReceiptModel(testCode, model);
        model.addAttribute("pending", pending);
        return "public/payment";
    }

    private void populateReceiptModel(String testCode, Model model) {
        if (BUNDLE.equalsIgnoreCase(testCode)) {
            model.addAttribute("testCode", BUNDLE);
            model.addAttribute("testName", "Complete Talent GPS System (4-in-1 Bundle)");
            model.addAttribute("testDescription",
                    "All four assessment instruments, unlocked in one payment.");
            model.addAttribute("testPrice", BUNDLE_PRICE);
            return;
        }

        AssessmentTest test = assessmentTestRepository.findByTestCode(testCode)
                .orElseThrow(() -> new NoSuchElementException("Unknown test: " + testCode));

        model.addAttribute("testCode", test.getTestCode());
        model.addAttribute("testName", test.getTestName());
        model.addAttribute("testDescription", test.getDescription());
        model.addAttribute("testPrice", test.getPriceKes());
    }

    public record PendingPayment(String testCode,
                                 String takerName,
                                 String takerEmail,
                                 String takerPhone) { }
}