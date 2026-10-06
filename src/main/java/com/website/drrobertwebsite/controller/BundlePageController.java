package com.website.drrobertwebsite.controller;

import com.website.drrobertwebsite.entity.TestAttempt;
import com.website.drrobertwebsite.service.TestAttemptService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.NoSuchElementException;

@Controller
public class BundlePageController {

    private final TestAttemptService testAttemptService;

    public BundlePageController(TestAttemptService testAttemptService) {
        this.testAttemptService = testAttemptService;
    }

    @GetMapping("/bundle/{bundleToken}")
    public String bundlePage(@PathVariable String bundleToken, Model model) {
        try {
            model.addAttribute("bundleToken", bundleToken);
            model.addAttribute("attempts", testAttemptService.getBundleAttempts(bundleToken));
            return "public/bundle";
        } catch (NoSuchElementException ex) {
            model.addAttribute("errorMessage",
                    "We couldn't find a bundle for this link. Please check that you "
                            + "copied the full URL from your email.");
            return "public/test-unavailable";
        }
    }
}