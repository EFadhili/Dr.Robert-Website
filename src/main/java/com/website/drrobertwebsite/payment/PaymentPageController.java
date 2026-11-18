package com.website.drrobertwebsite.payment;

import com.website.drrobertwebsite.entity.AssessmentTest;
import com.website.drrobertwebsite.payment.dto.CheckoutForm;
import com.website.drrobertwebsite.repository.AssessmentTestRepository;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.util.Map;
import java.util.NoSuchElementException;

@Controller
public class PaymentPageController {

    private static final Logger log = LoggerFactory.getLogger(PaymentPageController.class);

    private static final String BUNDLE = "BUNDLE";
    private static final BigDecimal BUNDLE_PRICE = new BigDecimal("1700");
    private static final String SESSION_KEY = "pendingPayment";

    /** Display names for the three donation funds. */
    private static final Map<String, String> FUND_NAMES = Map.of(
            "ENDOWMENT", "University Endowment Fund",
            "ORPHANS",   "Orphans Mentorship & Care",
            "CLINIC",    "Community Mentorship Clinics"
    );

    private static final Map<String, String> FUND_DESCRIPTIONS = Map.of(
            "ENDOWMENT", "Funding tuition bursaries and sustainable educational infrastructure.",
            "ORPHANS",   "School supplies, psycho-social support, and long-term career tracking.",
            "CLINIC",    "Subsidized school tours, career booklets, and regional counselling clinics."
    );

    private final AssessmentTestRepository assessmentTestRepository;

    public PaymentPageController(AssessmentTestRepository assessmentTestRepository) {
        this.assessmentTestRepository = assessmentTestRepository;
    }

    // ----------------------------------------------------------------
    // Assessment flow — POST /payment/prepare
    // ----------------------------------------------------------------

    @PostMapping("/payment/prepare")
    public String prepareAssessment(@Valid CheckoutForm form,
                                    BindingResult binding,
                                    HttpSession session,
                                    Model model) {

        if (binding.hasErrors()) {
            populateAssessmentReceipt(form.getTestCode(), model);
            model.addAttribute("checkoutForm", form);
            return "public/checkout";
        }

        PendingPayment pending = new PendingPayment(
                PaymentType.ASSESSMENT,
                form.getTestCode(),
                form.getTakerName(),
                form.getTakerEmail(),
                form.getTakerPhone(),
                null);   // amount resolved at /payment from the DB

        session.setAttribute(SESSION_KEY, pending);
        return "redirect:/payment?test=" + form.getTestCode();
    }

    // ----------------------------------------------------------------
    // Payment page — GET /payment?test=X OR /payment?type=DONATION
    // ----------------------------------------------------------------

    @GetMapping("/payment")
    public String paymentPage(@RequestParam(value = "test", required = false) String testCode,
                              @RequestParam(value = "type", required = false) String type,
                              HttpSession session,
                              Model model) {

        PendingPayment pending = (PendingPayment) session.getAttribute(SESSION_KEY);
        if (pending == null) {
            return "redirect:/tools";
        }

        if (pending.paymentType() == PaymentType.DONATION) {
            return renderDonationPayment(pending, model);
        }

        // ASSESSMENT
        if (testCode == null || !testCode.equalsIgnoreCase(pending.targetReference())) {
            return "redirect:/checkout?test=" + pending.targetReference();
        }
        return renderAssessmentPayment(pending, model);
    }

    private String renderAssessmentPayment(PendingPayment pending, Model model) {
        String testCode = pending.targetReference();

        populateAssessmentReceipt(testCode, model);
        model.addAttribute("pending", pending);
        model.addAttribute("paymentType", "ASSESSMENT");
        model.addAttribute("targetReference", testCode);
        return "public/payment";
    }

    private String renderDonationPayment(PendingPayment pending, Model model) {
        String fund = pending.targetReference();

        model.addAttribute("pending", pending);
        model.addAttribute("paymentType", "DONATION");
        model.addAttribute("targetReference", fund);

        model.addAttribute("testName", FUND_NAMES.getOrDefault(fund, "Donation"));
        model.addAttribute("testDescription", FUND_DESCRIPTIONS.getOrDefault(fund, ""));
        model.addAttribute("testPrice", pending.amount());
        return "public/payment";
    }

    private void populateAssessmentReceipt(String testCode, Model model) {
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

    // ----------------------------------------------------------------
    // Session payload
    // ----------------------------------------------------------------

    /**
     * One record for both flows. {@code paymentType} discriminates.
     * <ul>
     *   <li>ASSESSMENT: targetReference = testCode or "BUNDLE"; amount = null
     *       (looked up from DB at /payment).</li>
     *   <li>DONATION: targetReference = ENDOWMENT | ORPHANS | CLINIC;
     *       amount = user-chosen.</li>
     * </ul>
     */
    public record PendingPayment(
            PaymentType paymentType,
            String targetReference,
            String payerName,
            String payerEmail,
            String payerPhone,
            BigDecimal amount
    ) { }
}