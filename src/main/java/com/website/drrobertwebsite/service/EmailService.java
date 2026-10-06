package com.website.drrobertwebsite.service;


import com.website.drrobertwebsite.dto.AssessmentReportDto;
import com.website.drrobertwebsite.entity.TestAttempt;
import com.website.drrobertwebsite.dto.ContactForm;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.mail.recipient}")
    private String recipient;

    @Value("${app.mail.sender}")
    private String sender;

    @Value("${app.base-url}")
    private String baseUrl;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendContactNotification(ContactForm form) {
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");

            helper.setFrom(sender);
            helper.setTo(recipient);
            helper.setReplyTo(form.getEmail());
            helper.setSubject("New Appointment Request — " + humanIntent(form.getIntent()));
            helper.setText(buildBody(form), false);

            mailSender.send(mime);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to send contact notification email", ex);
        }
    }

    /**
     * Sends the requester a copy of their own appointment request, confirming
     * that it was received. CC'd to the office address so the professor can see
     * exactly what the requester was told.
     * <p>
     * Called only after {@link #sendContactNotification} has succeeded — if the
     * office never learns of the request, we must not tell the user it's been received.
     */
    public void sendContactConfirmation(ContactForm form) {
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");

            helper.setFrom(sender);
            helper.setTo(form.getEmail());
            helper.setCc(recipient);
            helper.setSubject("Your Appointment Request Has Been Received");
            helper.setText(buildConfirmationBody(form), false);

            mailSender.send(mime);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to send contact confirmation email", ex);
        }
    }

    private String buildConfirmationBody(ContactForm form) {
        String reference = buildReference(form);

        return """
            Dear %s,

            Thank you for reaching out to the Office of Career Services. This is a
            confirmation that we have received your appointment request.

            == REQUEST SUMMARY ==============================
              Reference       : %s
              Service Category: %s
              Submitted By    : %s
              Contact Email   : %s
              Contact Phone   : %s

            == YOUR MESSAGE ==================================
            %s
            ==================================================

            == WHAT HAPPENS NEXT =============================
            Your request has been forwarded to the Office of Career Services. You
            will receive a response with a proposed appointment slot within one
            business day.

            If your matter is urgent, you may reach the office directly:

              Email : rwafula@kibu.ac.ke
              Phone : +254 721 868 874

            Office Hours: Monday to Friday, 8:00 AM to 5:00 PM (EAT)

            Please keep this email as a record of your request. You may quote
            the reference number above in any follow-up correspondence.

            — Office of Career Services
              Kibabii University
            """.formatted(
                form.getFullName(),
                reference,
                humanIntent(form.getIntent()),
                form.getFullName(),
                form.getEmail(),
                (form.getPhone() == null || form.getPhone().isBlank()) ? "—" : form.getPhone(),
                form.getMessage()
        );
    }

    private String buildReference(ContactForm form) {
        // Deterministic, human-readable reference derived from the submission.
        // Not globally unique, but stable enough for the user to quote in follow-up.
        String initials = java.util.Arrays.stream(form.getFullName().split("\\s+"))
                .filter(s -> !s.isBlank())
                .map(s -> s.substring(0, 1).toUpperCase())
                .collect(java.util.stream.Collectors.joining());
        String suffix = String.format("%04d",
                Math.abs((form.getEmail() + form.getFullName()).hashCode()) % 10000);
        return "CAREER-" + initials + "-" + suffix;
    }

    public void sendAccessLink(TestAttempt attempt, String testName) {
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");

            helper.setFrom(sender);
            helper.setTo(attempt.getTakerEmail());
            helper.setSubject("Your Assessment Access Link — " + testName);
            helper.setText(buildAccessLinkBody(attempt, testName), false);

            mailSender.send(mime);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to send access link email", ex);
        }
    }

    /**
     * Sends the scored results to the test-taker and CCs the office address
     * configured as app.mail.recipient. The caller is responsible for invoking
     * this AFTER the submission transaction has committed, so a mail failure
     * never rolls back the saved results.
     */
    public void sendResultsReport(TestAttempt attempt,
                                  AssessmentReportDto report,
                                  String resultsUrl) {
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");

            helper.setFrom(sender);
            helper.setTo(attempt.getTakerEmail());
            helper.setCc(recipient);
            helper.setSubject("Your Assessment Results — " + report.testName());
            helper.setText(buildResultsBody(attempt, report, resultsUrl), false);

            mailSender.send(mime);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to send results email", ex);
        }
    }

    private String buildResultsBody(TestAttempt attempt,
                                    AssessmentReportDto report,
                                    String resultsUrl) {
        StringBuilder sb = new StringBuilder();

        sb.append("Hello ").append(attempt.getTakerName()).append(",\n\n");
        sb.append("Thank you for completing the ").append(report.testName()).append(".\n");
        sb.append("Your assessment has been scored and your results are ready.\n\n");

        // Only print the headline block if this test actually produces headline fields.
        boolean hasHeadline =
                report.hollandCode() != null
                        || report.dominantTemperament() != null
                        || report.assignedPathwayStream() != null;

        if (hasHeadline) {
            sb.append("== HEADLINE RESULT ==============================\n");
            if (report.hollandCode() != null) {
                sb.append("  Holland Code         : ").append(report.hollandCode()).append("\n");
            }
            if (report.dominantTemperament() != null) {
                sb.append("  Dominant Temperament : ").append(report.dominantTemperament()).append("\n");
            }
            if (report.assignedPathwayStream() != null) {
                sb.append("  Assigned Pathway     : ").append(report.assignedPathwayStream()).append("\n");
            }
            sb.append("\n");
        }

        sb.append("== DIMENSION BREAKDOWN ===========================\n");
        if (report.dimensions() == null || report.dimensions().isEmpty()) {
            sb.append("  No dimension breakdown available for this assessment.\n");
        } else {
            for (var d : report.dimensions()) {
                String pct = (d.percentage() == null) ? "0.00" : d.percentage().toPlainString();
                sb.append("  ").append(d.dimension())
                        .append(": ").append(pct).append("%")
                        .append("  (").append(d.rawScore())
                        .append(" of ").append(d.maxPossible()).append(")\n");
            }
        }
        sb.append("\n");

        sb.append("View your full online report, including narrative interpretation\n");
        sb.append("and recommended next steps, at:\n\n");
        sb.append(resultsUrl).append("\n\n");

        sb.append("This link is private and unique to you. A copy of this report has\n");
        sb.append("been forwarded to the Office of Career Services for continuity of\n");
        sb.append("advising.\n\n");

        sb.append("— Office of Career Services\n");
        sb.append("  Kibabii University\n");

        return sb.toString();
    }

    private String buildAccessLinkBody(TestAttempt attempt, String testName) {
        String accessUrl = baseUrl + "/test/" + attempt.getAccessToken();
        String resultsUrl = accessUrl + "/results";

        return """
            Hello %s,

            Your payment for the %s has been received. Here is your private access link:

            %s

            This link is unique to you. Please save it — you can return to it at any time
            to resume an unfinished attempt or view your results.

            After you submit your answers, your interpretation report will be available here:

            %s

            Please do not share this link. Anyone who has it can view your results.

            — Office of Career Services
            """.formatted(
                attempt.getTakerName(),
                testName,
                accessUrl,
                resultsUrl
        );
    }

    private String humanIntent(String key) {
        return switch (key) {
            case "career-screening" -> "Student Career Screening Follow-up";
            case "counseling"       -> "Private Counseling/Therapy Appointment";
            case "corporate"        -> "Corporate Consultation / Speaking Request";
            default                 -> "General Enquiry";
        };
    }

    private String buildBody(ContactForm form) {
        return """
                New appointment request received via the portfolio contact form.

                Intent Category : %s
                Full Name       : %s
                Email Address   : %s
                Mobile Phone    : %s

                Message / Reference Code:
                ----------------------------------------
                %s
                ----------------------------------------

                Reply directly to this email to respond to the sender.
                """.formatted(
                humanIntent(form.getIntent()),
                form.getFullName(),
                form.getEmail(),
                (form.getPhone() == null || form.getPhone().isBlank()) ? "—" : form.getPhone(),
                form.getMessage()
        );
    }

    public void sendBundleAccessLink(String takerEmail, String takerName, String bundleToken) {
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");
            String bundleUrl = baseUrl + "/bundle/" + bundleToken;

            helper.setFrom(sender);
            helper.setTo(takerEmail);
            helper.setSubject("Your Complete Talent GPS System — Access Link");
            helper.setText("""
                Hello %s,

                Your payment for the Complete Talent GPS System (4-in-1 Bundle)
                has been received. Your private bundle link is:

                %s

                From this link you can take all four assessments in sequence.
                Your progress is saved after each submission — you can return
                to the bundle at any time to continue with the next test.

                Please do not share this link. Anyone who has it can view your
                results.

                — Office of Career Services
                """.formatted(takerName, bundleUrl), false);
            mailSender.send(mime);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to send bundle access email", ex);
        }
    }
}