package com.website.drrobertwebsite.entity;

import jakarta.persistence.*;

/**
 * One answered item within a {@link TestAttempt}. Named AttemptResponse, not Response, to avoid
 * clashing with jakarta.ws / HTTP Response types elsewhere in the app.
 * <p>
 * {@code rawValue} covers both cases with one column: for DIMENSIONAL_PERCENTAGE tests it is
 * the selected Likert value (e.g. 0/1/2); for BINARY_CORRECT_COUNT it is 1 (correct) or 0
 * (incorrect), which the caller determines by comparing the submitted option to the question's
 * correct answer before saving.
 */
@Entity
@Table(name = "attempt_responses", uniqueConstraints = @UniqueConstraint(columnNames = {"test_attempt_id", "question_id"}))
public class AttemptResponse {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "test_attempt_id", nullable = false)
    private TestAttempt testAttempt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(nullable = false)
    private int rawValue;

    protected AttemptResponse() {
        // JPA
    }

    public AttemptResponse(TestAttempt testAttempt, Question question, int rawValue) {
        this.testAttempt = testAttempt;
        this.question = question;
        this.rawValue = rawValue;
    }

    public String getId() { return id; }
    public TestAttempt getTestAttempt() { return testAttempt; }
    public Question getQuestion() { return question; }
    public int getRawValue() { return rawValue; }
}
