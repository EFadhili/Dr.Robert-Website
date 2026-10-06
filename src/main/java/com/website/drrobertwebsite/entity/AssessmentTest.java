package com.website.drrobertwebsite.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * A single assessment tool (Temperament, Career Interest, Introvert/Extrovert, IQ/Reasoning, ...).
 * Deliberately named AssessmentTest, not Test, to avoid clashing with JUnit and to read clearly
 * in a testing-adjacent codebase.
 * <p>
 * Everything test-specific (dimensions, item wording, scoring maximums, response scale, pathway
 * routing) lives in {@link Question} rows and the {@code responseScaleJson} /
 * {@code pathwayRoutingJson} columns below -- NOT in Java code -- so a new or edited test is a
 * data change, not a code change. See {@code seed/} for how these are loaded from the JSON
 * seed files.
 */
@Entity
@Table(name = "assessment_tests")
public class AssessmentTest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    /** Stable machine-readable code, e.g. "TEMPERAMENT_CBE_ORIGINAL_24". Matches the seed file's testCode. */
    @Column(nullable = false, unique = true)
    private String testCode;

    @Column(nullable = false)
    private String testName;

    @Column(length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ScoringStrategyType scoringStrategy;

    @Column(length = 2000)
    private String instructionText;

    /** JSON blob of {type, values[], labels[]} -- see ResponseScaleDefinition. Stored as text to
     *  keep this entity generic across a 3-point, 5-point, or binary scale without needing a
     *  different table shape per test. */
    @Column(name = "response_scale_json", columnDefinition = "text")
    private String responseScaleJson;

    /** JSON array of {topDimensions[], route} -- only populated for tests that use it (Career). */
    @Column(name = "pathway_routing_json", columnDefinition = "text")
    private String pathwayRoutingJson;

    /** Lowest and highest value a single item's response can take (e.g. 0 and 2 for the
     *  No/Maybe/Yes CBC scale, or 1 and 5 for a future adult 5-point Likert scale). Kept as
     *  first-class columns -- not just buried in responseScaleJson -- because the scoring
     *  engine needs them to flip reverse-scored items correctly and must never have to parse
     *  JSON to find them. */
    @Column(nullable = false)
    private int scaleMinValue;

    @Column(nullable = false)
    private int scaleMaxValue;

    @Column(nullable = false)
    private BigDecimal priceKes;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "assessmentTest", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("itemOrder ASC")
    private List<Question> questions = new ArrayList<>();

    protected AssessmentTest() {
        // JPA
    }

    public AssessmentTest(String testCode, String testName, ScoringStrategyType scoringStrategy, BigDecimal priceKes) {
        this.testCode = testCode;
        this.testName = testName;
        this.scoringStrategy = scoringStrategy;
        this.priceKes = priceKes;
    }

    public String getId() { return id; }
    public String getTestCode() { return testCode; }
    public void setTestCode(String testCode) { this.testCode = testCode; }
    public String getTestName() { return testName; }
    public void setTestName(String testName) { this.testName = testName; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public ScoringStrategyType getScoringStrategy() { return scoringStrategy; }
    public void setScoringStrategy(ScoringStrategyType scoringStrategy) { this.scoringStrategy = scoringStrategy; }
    public String getInstructionText() { return instructionText; }
    public void setInstructionText(String instructionText) { this.instructionText = instructionText; }
    public String getResponseScaleJson() { return responseScaleJson; }
    public void setResponseScaleJson(String responseScaleJson) { this.responseScaleJson = responseScaleJson; }
    public String getPathwayRoutingJson() { return pathwayRoutingJson; }
    public void setPathwayRoutingJson(String pathwayRoutingJson) { this.pathwayRoutingJson = pathwayRoutingJson; }
    public int getScaleMinValue() { return scaleMinValue; }
    public void setScaleMinValue(int scaleMinValue) { this.scaleMinValue = scaleMinValue; }
    public int getScaleMaxValue() { return scaleMaxValue; }
    public void setScaleMaxValue(int scaleMaxValue) { this.scaleMaxValue = scaleMaxValue; }
    public BigDecimal getPriceKes() { return priceKes; }
    public void setPriceKes(BigDecimal priceKes) { this.priceKes = priceKes; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public List<Question> getQuestions() { return questions; }

    public void addQuestion(Question question) {
        questions.add(question);
        question.setAssessmentTest(this);
    }
}
