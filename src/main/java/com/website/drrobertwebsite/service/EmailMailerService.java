package com.website.drrobertwebsite.service;

import com.website.drrobertwebsite.dto.AssessmentReportDto;
import com.website.drrobertwebsite.dto.AttemptResultResponse;
import com.website.drrobertwebsite.dto.ContactForm;
import com.website.drrobertwebsite.entity.AttemptStatus;
import com.website.drrobertwebsite.entity.TestAttempt;
import com.website.drrobertwebsite.payment.PaymentTransaction;
import com.website.drrobertwebsite.repository.TestAttemptRepository;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Dual-recipient email dispatcher. Every public method fires and forgets
 * on the @Async thread pool -- controllers return immediately.
 * <p>
 * Two families of emails exist:
 * <ul>
 *   <li>Contact form submissions: a user confirmation receipt AND a
 *       separate administrative alert for the office.</li>
 *   <li>Assessment submissions: a user scorecard (with attached PDF) AND
 *       an administrative alert (with the same PDF).</li>
 * </ul>
 * Bundle purchases suppress per-test delivery entirely: the service waits
 * until every sibling attempt under the same bundleToken is SUBMITTED,
 * then compiles a single multi-page PDF and fires exactly one pair of
 * emails (user + prof).
 */
@Service
public class EmailMailerService {

    private static final Logger log = LoggerFactory.getLogger(EmailMailerService.class);

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final PdfReportService pdfReportService;
    private final TestAttemptRepository testAttemptRepository;

    @Value("${app.mail.recipient}")
    private String officeEmail;

    @Value("${app.mail.sender}")
    private String senderEmail;

    @Value("${app.base-url}")
    private String baseUrl;

    public EmailMailerService(JavaMailSender mailSender,
                              TemplateEngine templateEngine,
                              PdfReportService pdfReportService,
                              TestAttemptRepository testAttemptRepository) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.pdfReportService = pdfReportService;
        this.testAttemptRepository = testAttemptRepository;
    }

    // ================================================================
    // CONTACT FORM
    // ================================================================

    @Async("emailTaskExecutor")
    public void sendContactEmails(ContactForm form) {
        sendContactToOffice(form);
        sendContactToUser(form);
    }

    private void sendContactToOffice(ContactForm form) {
        try {
            Context ctx = new Context();
            ctx.setVariable("userName", form.getFullName());
            ctx.setVariable("userEmail", form.getEmail());
            ctx.setVariable("userPhone", form.getPhone());
            ctx.setVariable("inquiryIntent", humanIntent(form.getIntent()));
            ctx.setVariable("userMessage", form.getMessage());

            String html = templateEngine.process("email/prof-contact-email", ctx);

            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");
            helper.setFrom(senderEmail);
            helper.setTo(officeEmail);
            helper.setReplyTo(form.getEmail());
            helper.setSubject("New Client Intake — " + humanIntent(form.getIntent()));
            helper.setText(html, true);
            mailSender.send(mime);

            log.info("Contact intake email dispatched to office for {}", form.getEmail());
        } catch (Exception e) {
            log.warn("Failed to send contact email to office: {}", e.getMessage(), e);
        }
    }

    private void sendContactToUser(ContactForm form) {
        try {
            Context ctx = new Context();
            ctx.setVariable("userName", form.getFullName());
            ctx.setVariable("inquiryIntent", humanIntent(form.getIntent()));

            String html = templateEngine.process("email/user-contact-email", ctx);

            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");
            helper.setFrom(senderEmail);
            helper.setTo(form.getEmail());
            helper.setCc(officeEmail);
            helper.setSubject("Your Appointment Request Has Been Received");
            helper.setText(html, true);
            mailSender.send(mime);

            log.info("Contact receipt email dispatched to {}", form.getEmail());
        } catch (Exception e) {
            log.warn("Failed to send contact receipt to user {}: {}",
                    form.getEmail(), e.getMessage(), e);
        }
    }

    // ================================================================
    // ASSESSMENT SUBMISSIONS
    // ================================================================

    /**
     * Entry point from the submission controller. Decides between single
     * delivery and bundle aggregation, then dispatches accordingly.
     *
     * @param attempt        the just-submitted attempt
     * @param report         the scored report for that attempt
     * @param profileContext the caller's resolved profile (report +
     *                       test code + other tests if bundle) -- assembled by the
     *                       controller because it already has the DTO in hand
     */
    @Async("emailTaskExecutor")
    public void sendAssessmentEmails(TestAttempt attempt,
                                     AssessmentReportDto report,
                                     AssessmentEmailContext profileContext) {
        try {
            if (attempt.getBundleToken() == null || attempt.getBundleToken().isBlank()) {
                sendSingleAssessment(attempt, report, profileContext);
            } else {
                sendBundleAssessmentIfComplete(attempt);
            }
        } catch (Exception e) {
            // Never let an email failure bubble up to the caller.
            log.error("Unexpected failure in assessment email dispatch for attempt {}: {}",
                    attempt.getId(), e.getMessage(), e);
        }
    }

    private void sendSingleAssessment(TestAttempt attempt,
                                      AssessmentReportDto report,
                                      AssessmentEmailContext ctx) {
        byte[] pdf;
        try {
            pdf = pdfReportService.buildSingleReport(attempt, report);
        } catch (Exception e) {
            log.error("PDF build failed for attempt {}: {}", attempt.getId(), e.getMessage(), e);
            pdf = null;
        }

        String pdfName = safeFileName(report.testName()) + "-Report.pdf";

        dispatchUserAssessmentEmail(attempt,
                ctx.assignedPathway(),
                ctx.summaryMetrics(),
                pdf, pdfName,
                ctx.evaluationType());

        dispatchProfAssessmentEmail(attempt, report, pdf, pdfName, ctx.evaluationType());
    }

    private void sendBundleAssessmentIfComplete(TestAttempt attempt) {
        List<TestAttempt> siblings = testAttemptRepository
                .findByBundleToken(attempt.getBundleToken());

        boolean allDone = siblings.stream()
                .allMatch(a -> a.getStatus() == AttemptStatus.SUBMITTED);

        if (!allDone) {
            log.info("Bundle {} not yet complete ({} of {} submitted) — deferring email dispatch",
                    attempt.getBundleToken(),
                    siblings.stream().filter(a -> a.getStatus() == AttemptStatus.SUBMITTED).count(),
                    siblings.size());
            return;
        }

        // All siblings are done -- compile everything into one PDF.
        List<AssessmentReportDto> reports = siblings.stream()
                .map(a -> bundleReportFor(a))
                .collect(Collectors.toList());

        byte[] pdf;
        try {
            pdf = pdfReportService.buildBundleReport(attempt, reports);
        } catch (Exception e) {
            log.error("Bundle PDF build failed for {}: {}",
                    attempt.getBundleToken(), e.getMessage(), e);
            pdf = null;
        }

        String assignedPathway = reports.stream()
                .map(AssessmentReportDto::assignedPathwayStream)
                .filter(p -> p != null && !p.isBlank())
                .findFirst()
                .orElse("Multi-domain profile — see attached report");

        String summaryMetrics = reports.stream()
                .map(r -> summariseOne(r))
                .filter(s -> !s.isBlank())
                .collect(Collectors.joining(" | "));

        String pdfName = "Complete-Bundle-Assessment-Report.pdf";

        dispatchUserAssessmentEmail(attempt,
                assignedPathway, summaryMetrics,
                pdf, pdfName,
                "FULL SYSTEM BUNDLE");

        dispatchProfAssessmentEmail(attempt, reports.get(0), pdf, pdfName,
                "FULL SYSTEM BUNDLE");

        log.info("Unified bundle email dispatched for token {} ({} reports)",
                attempt.getBundleToken(), reports.size());
    }

    // ----------------------------------------------------------------
    // Individual dispatchers
    // ----------------------------------------------------------------

    private void dispatchUserAssessmentEmail(TestAttempt attempt,
                                             String assignedPathway,
                                             String summaryMetrics,
                                             byte[] pdf, String pdfName,
                                             String evaluationType) {
        try {
            Context ctx = new Context();
            ctx.setVariable("userName", attempt.getTakerName());
            ctx.setVariable("assignedPathway", assignedPathway);
            ctx.setVariable("summaryMetrics", summaryMetrics);
            ctx.setVariable("contactUrl", baseUrl + "/contact");

            String html = templateEngine.process("email/user-assessment-email", ctx);

            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
            helper.setFrom(senderEmail);
            helper.setTo(attempt.getTakerEmail());
            helper.setCc(officeEmail);
            helper.setSubject("Your Talent GPS Evaluation — " + evaluationType);
            helper.setText(html, true);

            if (pdf != null) {
                helper.addAttachment(pdfName, new ByteArrayResource(pdf),
                        "application/pdf");
            }
            mailSender.send(mime);

            log.info("User assessment email sent to {} (attachment: {})",
                    attempt.getTakerEmail(), pdf != null ? pdfName : "none");
        } catch (Exception e) {
            log.warn("Failed to send user assessment email for attempt {}: {}",
                    attempt.getId(), e.getMessage(), e);
        }
    }

    private void dispatchProfAssessmentEmail(TestAttempt attempt,
                                             AssessmentReportDto report,
                                             byte[] pdf, String pdfName,
                                             String evaluationType) {
        try {
            Context ctx = new Context();
            ctx.setVariable("userName", attempt.getTakerName());
            ctx.setVariable("userEmail", attempt.getTakerEmail());
            ctx.setVariable("userPhone", attempt.getTakerPhone());
            ctx.setVariable("gateway", "M-Pesa");
            ctx.setVariable("evaluationType", evaluationType);
            ctx.setVariable("assignedPathway",
                    report.assignedPathwayStream() == null
                            ? "Multi-domain"
                            : report.assignedPathwayStream());

            String html = templateEngine.process("email/prof-assessment-email", ctx);

            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
            helper.setFrom(senderEmail);
            helper.setTo(officeEmail);
            helper.setReplyTo(attempt.getTakerEmail());
            helper.setSubject("Assessment Alert — " + attempt.getTakerName()
                    + " (" + evaluationType + ")");
            helper.setText(html, true);

            if (pdf != null) {
                helper.addAttachment(pdfName, new ByteArrayResource(pdf),
                        "application/pdf");
            }
            mailSender.send(mime);

            log.info("Office assessment alert sent for attempt {}", attempt.getId());
        } catch (Exception e) {
            log.warn("Failed to send office assessment alert for attempt {}: {}",
                    attempt.getId(), e.getMessage(), e);
        }
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    /**
     * Wraps the raw {@code getReport()} call so we don't need the
     * TestAttemptService reference inside this service. The controller
     * layer populates these in the {@link AssessmentEmailContext}, and
     * the bundle path assembles them by calling the same report source.
     */
    private AssessmentReportDto bundleReportFor(TestAttempt a) {
        // The controller passes fully-built reports in the context. For
        // bundle aggregation we do NOT re-query the report service here to
        // avoid a circular dependency -- instead, we build a minimal
        // summary DTO from the persisted AttemptResult rows via the
        // attempt's own results relationship (already eagerly available
        // after submission).
        return AssessmentEmailContext.reportFromAttempt(a);
    }

    private String summariseOne(AssessmentReportDto r) {
        if (r.hollandCode() != null) return "Holland Code: " + r.hollandCode();
        if (r.dominantTemperament() != null) return "Temperament: " + r.dominantTemperament();
        if (r.dimensions() != null && r.dimensions().size() == 1) {
            var d = r.dimensions().get(0);
            return d.dimension() + ": " + d.percentage() + "%";
        }
        return "";
    }

    private String humanIntent(String key) {
        return switch (key) {
            case "career-screening" -> "Student Career Screening Follow-up";
            case "counseling" -> "Private Counseling/Therapy Appointment";
            case "corporate" -> "Corporate Consultation / Speaking Request";
            default -> "General Enquiry";
        };
    }

    private String safeFileName(String source) {
        if (source == null) return "Assessment";
        return source.replaceAll("[^a-zA-Z0-9\\-]", "-")
                .replaceAll("-+", "-")
                .replaceAll("(^-|-$)", "");
    }

    // ================================================================
    // Supporting context object
    // ================================================================

    /**
     * Small carrier passed by the controller so the mailer doesn't need a
     * dependency on TestAttemptService (which would create a circular
     * reference, since the service calls the mailer). The controller
     * builds this from data it already has.
     */
    public record AssessmentEmailContext(
            String assignedPathway,
            String summaryMetrics,
            String evaluationType
    ) {
        public static AssessmentReportDto reportFromAttempt(TestAttempt a) {
            // Fallback minimal report constructed from the attempt's
            // persisted results. Used only in the bundle aggregation path
            // when a full report isn't available in memory.
            var dims = a.getResults().stream()
                    .map(r -> new AttemptResultResponse.DimensionResultDto(
                            r.getDimension(),
                            r.getRawScore(),
                            r.getMaxPossible(),
                            r.getPercentage()))
                    .toList();

            return new AssessmentReportDto(
                    a.getAssessmentTest().getTestCode(),
                    a.getAssessmentTest().getTestName(),
                    null, null, null,
                    dims,
                    List.of());
        }
    }

    @Async("emailTaskExecutor")
    public void sendAccessLinkEmail(TestAttempt attempt, String testName) {
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");
            String accessUrl = baseUrl + "/test/" + attempt.getAccessToken();

            helper.setFrom(senderEmail);
            helper.setTo(attempt.getTakerEmail());
            helper.setSubject("Your Assessment Access Link — " + testName);
            helper.setText("""
                    Hello %s,
                    
                    Your payment has been received. Here is your private access link:
                    
                    %s
                    
                    Please do not share this link. Anyone who has it can view your results.
                    
                    —Dr. Robert Wafula
                    """.formatted(attempt.getTakerName(), accessUrl), false);
            mailSender.send(mime);
            log.info("Access link email sent to {}", attempt.getTakerEmail());
        } catch (Exception e) {
            log.warn("Failed to send access link email: {}", e.getMessage(), e);
        }
    }

    @Async("emailTaskExecutor")
    public void sendBundleAccessLinkEmail(String bundleToken, String takerName, String takerEmail) {
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");
            String bundleUrl = baseUrl + "/bundle/" + bundleToken;

            helper.setFrom(senderEmail);
            helper.setTo(takerEmail);
            helper.setSubject("Your Complete Assessments — Access Link");
            helper.setText("""
                    Hello %s,
                    
                    Your payment for the Complete Bundle Assessments has been received.
                    Your private bundle link is:
                    
                    %s
                    
                    From this link you can take all four assessments in sequence.
                    Progress is saved after each submission.
                    
                    —Dr. Robert Wafula
                    """.formatted(takerName, bundleUrl), false);
            mailSender.send(mime);
            log.info("Bundle access link email sent to {}", takerEmail);
        } catch (Exception e) {
            log.warn("Failed to send bundle access link email: {}", e.getMessage(), e);
        }
    }

    @Async("emailTaskExecutor")
    public void sendDonationThankYou(PaymentTransaction tx, String fundDisplayName) {
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");

            helper.setFrom(senderEmail);
            helper.setTo(tx.getUserEmail());
            helper.setCc(officeEmail);
            helper.setSubject("Thank You for Supporting the " + fundDisplayName);
            helper.setText("""
                    Hello %s,
                    
                    Thank you for your generous contribution of Ksh %s to the %s.
                    
                    Your donation reference is %s. A formal acknowledgement receipt
                    will follow within two working days.
                    
                    —Dr. Robert Wafula
                    """.formatted(
                    tx.getUserName(),
                    tx.getAmount().toPlainString(),
                    fundDisplayName,
                    tx.getPaymentReference()), false);
            mailSender.send(mime);

            log.info("Donation thank-you email sent to {}", tx.getUserEmail());
        } catch (Exception e) {
            log.warn("Failed to send donation thank-you email: {}", e.getMessage(), e);
        }
    }
}