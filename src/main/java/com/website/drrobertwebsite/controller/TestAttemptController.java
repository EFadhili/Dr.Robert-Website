package com.website.drrobertwebsite.controller;

import com.website.drrobertwebsite.dto.AssessmentReportDto;
import com.website.drrobertwebsite.dto.AttemptResultResponse;
import com.website.drrobertwebsite.dto.CreateAttemptRequest;
import com.website.drrobertwebsite.dto.CreateAttemptResponse;
import com.website.drrobertwebsite.dto.SubmitAttemptRequest;
import com.website.drrobertwebsite.entity.TestAttempt;
import com.website.drrobertwebsite.service.EmailMailerService;
import com.website.drrobertwebsite.service.TestAttemptService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/attempts")
public class TestAttemptController {

    private static final Logger log = LoggerFactory.getLogger(TestAttemptController.class);

    private final TestAttemptService testAttemptService;
    private final EmailMailerService emailMailerService;

    @Value("${app.base-url}")
    private String baseUrl;

    public TestAttemptController(TestAttemptService testAttemptService,
                                 EmailMailerService emailMailerService) {
        this.testAttemptService = testAttemptService;
        this.emailMailerService = emailMailerService;
    }

    @PostMapping
    public ResponseEntity<CreateAttemptResponse> createAttempt(
            @Valid @RequestBody CreateAttemptRequest request) {

        TestAttempt attempt = testAttemptService.createAttempt(
                request.testCode(), request.takerName(), request.takerEmail(),
                request.takerPhone(), request.paymentReference());

        return ResponseEntity.ok(new CreateAttemptResponse(
                attempt.getId(),
                attempt.getAccessToken(),
                "/test/" + attempt.getAccessToken()));
    }

    @PostMapping("/{accessToken}/submit")
    public ResponseEntity<AttemptResultResponse> submit(
            @PathVariable String accessToken,
            @Valid @RequestBody SubmitAttemptRequest request) {

        // The submission transaction commits inside this call.
        AttemptResultResponse response = testAttemptService.submit(accessToken, request.answers());

        // Fire-and-forget the notification. If the attempt belongs to a bundle
        // that isn't yet complete, the mailer quietly defers until all siblings
        // are submitted.
        try {
            TestAttempt attempt = testAttemptService.getAttemptForNotification(accessToken);
            AssessmentReportDto report = testAttemptService.getReport(accessToken);

            String assignedPathway = resolveAssignedPathway(report);
            String summaryMetrics  = buildSummaryLine(report);
            String evaluationType  = attempt.getBundleToken() != null
                    ? "FULL SYSTEM BUNDLE"
                    : report.testName();

            EmailMailerService.AssessmentEmailContext ctx =
                    new EmailMailerService.AssessmentEmailContext(
                            assignedPathway, summaryMetrics, evaluationType);

            emailMailerService.sendAssessmentEmails(attempt, report, ctx);
        } catch (Exception ex) {
            log.warn("Could not queue assessment emails for token {}: {}",
                    accessToken, ex.getMessage());
        }

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{accessToken}/results")
    public ResponseEntity<AttemptResultResponse> getResults(@PathVariable String accessToken) {
        return ResponseEntity.ok(testAttemptService.getResults(accessToken));
    }

    // ----------------------------------------------------------------
    // Display helpers — build the short strings that go into the user's
    // scorecard email. Kept here (not in the mailer) because they're
    // presentation concerns and the mailer should stay template-agnostic.
    // ----------------------------------------------------------------

    private String resolveAssignedPathway(AssessmentReportDto r) {
        if (r.assignedPathwayStream() != null && !r.assignedPathwayStream().isBlank()) {
            return r.assignedPathwayStream();
        }
        if (r.dominantTemperament() != null && !r.dominantTemperament().isBlank()) {
            return r.dominantTemperament();
        }
        if (r.dimensions() != null && !r.dimensions().isEmpty()) {
            return r.dimensions().get(0).dimension();
        }
        return "See attached report";
    }

    private String buildSummaryLine(AssessmentReportDto r) {
        List<String> parts = new ArrayList<>();
        if (r.hollandCode() != null) {
            parts.add("Holland Code: " + r.hollandCode());
        }
        if (r.dominantTemperament() != null) {
            parts.add("Temperament: " + r.dominantTemperament());
        }
        if (parts.isEmpty() && r.dimensions() != null && !r.dimensions().isEmpty()) {
            var d = r.dimensions().get(0);
            parts.add(d.dimension() + ": " + d.percentage() + "%");
        }
        return String.join(" | ", parts);
    }
}