package com.website.drrobertwebsite.payment;

import com.website.drrobertwebsite.payment.PaymentPageController.PendingPayment;
import com.website.drrobertwebsite.payment.dto.SupportForm;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import java.math.BigDecimal;
import java.util.Set;

@Controller
public class SupportPageController {

    private static final Logger log = LoggerFactory.getLogger(SupportPageController.class);

    private static final String SESSION_KEY = "pendingPayment";
    private static final Set<String> VALID_FUNDS = Set.of("ENDOWMENT", "ORPHANS", "CLINIC");

    @GetMapping("/support")
    public String supportPage(Model model) {
        if (!model.containsAttribute("supportForm")) {
            model.addAttribute("supportForm", new SupportForm());
        }
        return "public/support";
    }

    @PostMapping("/donation/prepare")
    public String prepare(@Valid @ModelAttribute("supportForm") SupportForm form,
                          BindingResult binding,
                          HttpSession session,
                          Model model) {

        if (binding.hasErrors()) {
            return "public/support";
        }

        if (!VALID_FUNDS.contains(form.getTargetReference())) {
            binding.rejectValue("targetReference", "invalid",
                    "Please select a valid fund.");
            return "public/support";
        }

        PendingPayment pending = new PendingPayment(
                PaymentType.DONATION,
                form.getTargetReference(),
                form.getDonorName(),
                form.getDonorEmail(),
                form.getDonorPhone(),
                form.getAmount());

        session.setAttribute(SESSION_KEY, pending);
        log.info("Donation prepared. fund={} amount={} donor={}",
                form.getTargetReference(), form.getAmount(), form.getDonorEmail());

        return "redirect:/payment?type=DONATION";
    }

    @GetMapping("/donation/thank-you")
    public String donationThankYou() {
        return "public/donation-thank-you";
    }
}