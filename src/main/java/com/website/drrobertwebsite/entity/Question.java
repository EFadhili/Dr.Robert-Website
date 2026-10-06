package com.website.drrobertwebsite.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

/**
 * A single item within an {@link AssessmentTest}.
 * <p>
 * Two families of fields live here on purpose, rather than splitting into two entities:
 * (1) the original Likert-style fields (prompt, dimension, reverseScored) used by Temperament,
 * Career, and Introvert/Extrovert; and (2) the reasoning-test fields added below, used by the
 * BINARY_CORRECT_COUNT strategy. A question only ever populates one family, driven entirely by
 * which AssessmentTest it belongs to -- nothing here enforces that at the DB level, so keep
 * that invariant in the seed loader / service layer.
 */
@Entity
@Table(name = "questions")
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assessment_test_id", nullable = false)
    private AssessmentTest assessmentTest;

    @Column(nullable = false)
    private int itemOrder;

    // --- Likert-style fields (Temperament / Career / Introvert-Extrovert) ---

    @Column(length = 1000)
    private String prompt;

    /** Free-text dimension code, e.g. "SANGUINE" or "REALISTIC". Null/unused for reasoning items. */
    private String dimension;

    @Column(nullable = false)
    private boolean reverseScored = false;

    // --- Reasoning-test fields (BINARY_CORRECT_COUNT strategy) ---

    /** "image" or "text" -- which of promptSvg/promptText is populated. Null for Likert-style tests. */
    @Column(name = "prompt_type")
    private String promptType;

    @Column(name = "prompt_svg", columnDefinition = "text")
    private String promptSvg;

    @Column(name = "prompt_text", columnDefinition = "text")
    private String promptText;

    /** "image" or "text" -- which content field every QuestionOption below populates. */
    @Column(name = "option_type")
    private String optionType;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("optionOrder ASC")
    private List<QuestionOption> options = new ArrayList<>();

    @Column(name = "correct_option_index")
    private Integer correctOptionIndex;

    /** "A".."F" -- convenience mirror of correctOptionIndex, matches the seed JSON directly. */
    @Column(name = "correct_option_id", length = 1)
    private String correctOptionId;

    @Column(name = "option_count")
    private Integer optionCount;

    @Column(name = "category")
    private String category;

    @Column(name = "difficulty_tier")
    private Integer difficultyTier;

    @Column(name = "domain")
    private String domain;

    protected Question() {
        // JPA
    }

    /** Constructor for the existing Likert-style tests -- unchanged, do not modify call sites. */
    public Question(int itemOrder, String prompt, String dimension, boolean reverseScored) {
        this.itemOrder = itemOrder;
        this.prompt = prompt;
        this.dimension = dimension;
        this.reverseScored = reverseScored;
    }

    /** Constructor for reasoning-test (binary, image/text) items. Options are added separately
     *  via {@link #addOption(QuestionOption)} after construction, same pattern as
     *  AssessmentTest.addQuestion(Question). */
    public Question(int itemOrder, String category, String domain, Integer difficultyTier,
                    String promptType, String promptSvg, String promptText, String optionType,
                    Integer correctOptionIndex, String correctOptionId, Integer optionCount) {
        this.itemOrder = itemOrder;
        this.category = category;
        this.domain = domain;
        this.difficultyTier = difficultyTier;
        this.promptType = promptType;
        this.promptSvg = promptSvg;
        this.promptText = promptText;
        this.optionType = optionType;
        this.correctOptionIndex = correctOptionIndex;
        this.correctOptionId = correctOptionId;
        this.optionCount = optionCount;
    }

    public void addOption(QuestionOption option) {
        options.add(option);
        option.setQuestion(this);
    }

    public String getId() { return id; }
    public AssessmentTest getAssessmentTest() { return assessmentTest; }
    public void setAssessmentTest(AssessmentTest assessmentTest) { this.assessmentTest = assessmentTest; }
    public int getItemOrder() { return itemOrder; }
    public String getPrompt() { return prompt; }
    public String getDimension() { return dimension; }
    public boolean isReverseScored() { return reverseScored; }

    public String getPromptType() { return promptType; }
    public String getPromptSvg() { return promptSvg; }
    public String getPromptText() { return promptText; }
    public String getOptionType() { return optionType; }
    public List<QuestionOption> getOptions() { return options; }
    public Integer getCorrectOptionIndex() { return correctOptionIndex; }
    public String getCorrectOptionId() { return correctOptionId; }
    public Integer getOptionCount() { return optionCount; }
    public String getCategory() { return category; }
    public Integer getDifficultyTier() { return difficultyTier; }
    public String getDomain() { return domain; }
}
