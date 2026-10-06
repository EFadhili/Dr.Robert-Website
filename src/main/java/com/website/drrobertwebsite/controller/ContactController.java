package com.website.drrobertwebsite.controller;

import com.website.drrobertwebsite.dto.ContactForm;
import com.website.drrobertwebsite.service.EmailMailerService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Controller
public class ContactController {

    private final EmailMailerService emailMailerService;
    private static final Logger log = LoggerFactory.getLogger(ContactController.class);

    public ContactController(EmailMailerService emailMailerService) {
        this.emailMailerService = emailMailerService;
    }

    @GetMapping("/contact")
    public String contactPage(Model model) {
        if (!model.containsAttribute("contactForm")) {
            model.addAttribute("contactForm", new ContactForm());
        }
        return "public/contact";
    }

    @PostMapping("/contact/submit")
    public String submitContactForm(
            @Valid @ModelAttribute("contactForm") ContactForm form,
            BindingResult binding,
            RedirectAttributes redirect
    ) {
        if (binding.hasErrors()) {
            return "public/contact";
        }

        // The mailer runs both dispatches (office alert + user receipt) on an
        // async thread. It catches its own exceptions internally, so this call
        // cannot throw and cannot roll back the submission.
        emailMailerService.sendContactEmails(form);

        redirect.addFlashAttribute("successMessage",
                "Your appointment request has been sent. A confirmation has been emailed to you, "
                        + "and the office will be in touch within one business day.");
        return "redirect:/contact";
    }
}