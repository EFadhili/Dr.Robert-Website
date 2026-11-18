package com.website.drrobertwebsite.controller;

import com.website.drrobertwebsite.entity.TestAttempt;
import com.website.drrobertwebsite.dto.AssessmentReportDto;
import com.website.drrobertwebsite.dto.TestTakingSessionDto;
import com.website.drrobertwebsite.service.TestAttemptService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.NoSuchElementException;

/**
 * Serves the browser-facing pages for taking a test and viewing results.
 * Distinct from {@link TestAttemptController}, which exposes the JSON APIs
 * that the JavaScript in these pages calls.
 */
@Controller
public class TestPageController {

    private final TestAttemptService testAttemptService;

    public TestPageController(TestAttemptService testAttemptService) {
        this.testAttemptService = testAttemptService;
    }

    /**
     * The test-taking page. The access token IS the authorization -- anyone
     * holding a valid token can take the attempt. Invalid tokens, already-submitted
     * attempts, and expired attempts all land on a friendly error page rather than
     * a raw stack trace.
     */
    @GetMapping("/test/{accessToken}")
    public String testPage(@PathVariable String accessToken, Model model) {
        try {
            TestTakingSessionDto session = testAttemptService.getSessionForTaking(accessToken);
            int totalPages = (session.questions().size() + 4) / 5;  // ceil division

            model.addAttribute("testSession", session);
            model.addAttribute("accessToken", accessToken);
            model.addAttribute("totalPages", totalPages);
            return "public/test-runner";
        } catch (NoSuchElementException ex) {
            model.addAttribute("errorMessage",
                    "We couldn't find an assessment for this link. Please check that you copied "
                            + "the full URL from your email, or contact Dr. Robert Wafula for assistance.");
            return "public/test-unavailable";
        } catch (IllegalStateException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "public/test-unavailable";
        }
    }

    /**
     * Results page. The JavaScript on this page fetches the actual scores from
     * {@code GET /api/attempts/{accessToken}/results} and renders them client-side,
     * so this handler only needs to confirm the token exists and pass it through.
     */
    @GetMapping("/test/{accessToken}/results")
    public String resultsPage(@PathVariable String accessToken, Model model) {
        try {
            AssessmentReportDto report = testAttemptService.getReport(accessToken);
            TestAttempt attempt = testAttemptService.getAttemptForNotification(accessToken);

            model.addAttribute("report", report);
            model.addAttribute("accessToken", accessToken);
            model.addAttribute("bundleToken", attempt.getBundleToken());
            return "public/test-results";
        } catch (NoSuchElementException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "public/test-unavailable";
        } catch (IllegalStateException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return "public/test-unavailable";
        }
    }
}