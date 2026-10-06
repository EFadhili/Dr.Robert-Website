package com.website.drrobertwebsite.controller;

import com.website.drrobertwebsite.entity.AssessmentTest;
import com.website.drrobertwebsite.payment.dto.CheckoutForm;
import com.website.drrobertwebsite.repository.AssessmentTestRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class PreviewController {

    private final AssessmentTestRepository assessmentTestRepository;

    public PreviewController(AssessmentTestRepository assessmentTestRepository) {
        this.assessmentTestRepository = assessmentTestRepository;
    }

    // ----------------------------------------------------------------
    // Static preview routes
    // ----------------------------------------------------------------

    @GetMapping("/")
    public String home() {
        return "public/index";
    }

    @GetMapping("/services")
    public String services() {
        return "public/services";
    }

    @GetMapping("/publications")
    public String publications() {
        return "public/publications";
    }

    @GetMapping("/about/bio")
    public String bio() {
        return "public/about/bio";
    }

    @GetMapping("/about/awards")
    public String awards() {
        return "public/about/awards";
    }

    @GetMapping("/about/outreach")
    public String outreach() {
        return "public/about/outreach";
    }

    @GetMapping("/tools")
    public String tools() {
        return "public/tools";
    }

    @GetMapping("/support")
    public String support() {
        return "public/support";
    }

    // ----------------------------------------------------------------
    // Checkout
    // ----------------------------------------------------------------

    @GetMapping("/checkout")
    public String checkout(@RequestParam(value = "test", required = false) String testParam,
                           Model model,
                           RedirectAttributes redirect) {

        if (testParam == null || testParam.isBlank()) {
            redirect.addFlashAttribute("errorMessage",
                    "Please select an assessment to proceed.");
            return "redirect:/tools";
        }

        CheckoutForm form = new CheckoutForm();

        if ("BUNDLE".equalsIgnoreCase(testParam)) {
            form.setTestCode("BUNDLE");
            model.addAttribute("testCode", "BUNDLE");
            model.addAttribute("testName", "Complete Talent GPS System (4-in-1 Bundle)");
            model.addAttribute("testDescription",
                    "All four assessment instruments, unlocked in one payment and taken in guided sequence.");
            model.addAttribute("testPrice", 1700);
        } else {
            String testCode = mapShortCodeToTestCode(testParam);
            if (testCode == null) {
                redirect.addFlashAttribute("errorMessage",
                        "We couldn't recognise that assessment. Please choose one from the list.");
                return "redirect:/tools";
            }

            AssessmentTest test = assessmentTestRepository.findByTestCode(testCode).orElse(null);
            if (test == null) {
                redirect.addFlashAttribute("errorMessage",
                        "This assessment is coming soon. Please check back shortly.");
                return "redirect:/tools";
            }

            form.setTestCode(test.getTestCode());
            model.addAttribute("testCode", test.getTestCode());
            model.addAttribute("testName", test.getTestName());
            model.addAttribute("testDescription", test.getDescription());
            model.addAttribute("testPrice", test.getPriceKes());
        }

        model.addAttribute("checkoutForm", form);
        return "public/checkout";
    }

    private String mapShortCodeToTestCode(String shortCode) {
        return switch (shortCode.toUpperCase()) {
            case "TEMPERAMENT" -> "TEMPERAMENT_CBE_ORIGINAL_24";
            case "CAREER"      -> "CAREER_RIASEC_HYBRID_18";
            case "IPIP"        -> "IPIP_EXTRAVERSION_20";
            case "IQ"          -> "REASONING_MIXED_44";
            default            -> null;
        };
    }
}