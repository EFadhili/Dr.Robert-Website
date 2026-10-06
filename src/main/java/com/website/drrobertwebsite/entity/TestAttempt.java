package com.website.drrobertwebsite.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * A single paid, single-use attempt at one {@link AssessmentTest}.
 * <p>
 * Deliberately has NO link to a User entity -- per the agreed design, this platform has no
 * accounts/login. Contact details are captured directly here (this is exactly the information
 * an M-Pesa STK push needs anyway), and {@code accessToken} is the random, unguessable link
 * emailed/SMS'd to the test-taker at payment confirmation, used to resume an in-progress
 * attempt or view results later -- with zero auth system behind it.
 * <p>
 * {@code paymentReference} is a plain string on purpose: this module does not know or care how
 * payment was confirmed (M-Pesa checkout request ID, etc.) -- the payments module is expected
 * to create this row (via TestAttemptService) only once it already has a successful payment,
 * and to pass that reference through for audit/support purposes.
 */
@Entity
@Table(name = "test_attempts")
public class TestAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assessment_test_id", nullable = false)
    private AssessmentTest assessmentTest;

    @Column(nullable = false)
    private String takerName;

    @Column(nullable = false)
    private String takerEmail;

    @Column(nullable = false)
    private String takerPhone;

    @Column(nullable = false, unique = true)
    private String paymentReference;

    @Column(nullable = false, unique = true)
    private String accessToken;

    @Column(name = "bundle_token")
    private String bundleToken;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AttemptStatus status = AttemptStatus.PAID;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    private Instant submittedAt;

    @OneToMany(mappedBy = "testAttempt", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AttemptResponse> responses = new ArrayList<>();

    @OneToMany(mappedBy = "testAttempt", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AttemptResult> results = new ArrayList<>();

    protected TestAttempt() {
        // JPA
    }

    public TestAttempt(AssessmentTest assessmentTest, String takerName, String takerEmail,
                        String takerPhone, String paymentReference, String accessToken) {
        this.assessmentTest = assessmentTest;
        this.takerName = takerName;
        this.takerEmail = takerEmail;
        this.takerPhone = takerPhone;
        this.paymentReference = paymentReference;
        this.accessToken = accessToken;
    }

    public String getId() { return id; }
    public AssessmentTest getAssessmentTest() { return assessmentTest; }
    public String getTakerName() { return takerName; }
    public String getTakerEmail() { return takerEmail; }
    public String getTakerPhone() { return takerPhone; }
    public String getPaymentReference() { return paymentReference; }
    public String getAccessToken() { return accessToken; }
    public String getBundleToken() { return bundleToken; }
    public void setBundleToken(String bundleToken) { this.bundleToken = bundleToken; }
    public AttemptStatus getStatus() { return status; }
    public void setStatus(AttemptStatus status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public List<AttemptResponse> getResponses() { return responses; }
    public List<AttemptResult> getResults() { return results; }
}
