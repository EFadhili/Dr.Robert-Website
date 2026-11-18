package com.website.drrobertwebsite.service;

import com.website.drrobertwebsite.dto.AssessmentReportDto;
import com.website.drrobertwebsite.dto.TestTakingSessionDto;
import com.website.drrobertwebsite.entity.*;
import com.website.drrobertwebsite.interpretation.PathwayRoutingResolver;
import com.website.drrobertwebsite.interpretation.SpectrumBlendFormatter;
import com.website.drrobertwebsite.interpretation.SpectrumResult;
import com.website.drrobertwebsite.repository.AssessmentTestRepository;
import com.website.drrobertwebsite.repository.AttemptResponseRepository;
import com.website.drrobertwebsite.repository.AttemptResultRepository;
import com.website.drrobertwebsite.repository.TestAttemptRepository;
import com.website.drrobertwebsite.scoring.DimensionScore;
import com.website.drrobertwebsite.scoring.ScoringStrategy;
import com.website.drrobertwebsite.scoring.ScoringStrategyResolver;
import com.website.drrobertwebsite.dto.AnswerDto;
import com.website.drrobertwebsite.dto.AttemptResultResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.SecureRandom;
import java.util.*;
import java.util.stream.Collectors;

/**
 * The single orchestration point for taking a test, deliberately kept free of any
 * payment-specific logic -- callers (the payments module, once it exists) are expected to have
 * already confirmed an M-Pesa payment before calling {@link #createAttempt}. This class does
 * not verify payment itself; it trusts that {@code paymentReference} represents a confirmed
 * transaction, per the agreed "attempts only exist after successful payment" design.
 * <p>
 * Emailing/SMS'ing the taker and the professor their results is intentionally NOT done here --
 * that belongs to a notifications module reacting to a "results ready" event/callback, kept
 * separate so this class stays testable without a mail/SMS dependency.
 */
@Service
public class TestAttemptService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOP_N_FOR_SPECTRUM = 2;

    private final AssessmentTestRepository assessmentTestRepository;
    private final TestAttemptRepository testAttemptRepository;
    private final AttemptResponseRepository attemptResponseRepository;
    private final AttemptResultRepository attemptResultRepository;
    private final ScoringStrategyResolver scoringStrategyResolver;
    private final SpectrumBlendFormatter spectrumBlendFormatter;
    private final PathwayRoutingResolver pathwayRoutingResolver;
    private final ObjectMapper objectMapper;
    private static final Logger log = LoggerFactory.getLogger(TestAttemptService.class);


    public TestAttemptService(AssessmentTestRepository assessmentTestRepository,
                              TestAttemptRepository testAttemptRepository,
                              AttemptResponseRepository attemptResponseRepository,
                              AttemptResultRepository attemptResultRepository,
                              ScoringStrategyResolver scoringStrategyResolver,
                              SpectrumBlendFormatter spectrumBlendFormatter,
                              PathwayRoutingResolver pathwayRoutingResolver,
                              ObjectMapper objectMapper) {
        this.assessmentTestRepository = assessmentTestRepository;
        this.testAttemptRepository = testAttemptRepository;
        this.attemptResponseRepository = attemptResponseRepository;
        this.attemptResultRepository = attemptResultRepository;
        this.scoringStrategyResolver = scoringStrategyResolver;
        this.spectrumBlendFormatter = spectrumBlendFormatter;
        this.pathwayRoutingResolver = pathwayRoutingResolver;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public TestAttempt createAttempt(String testCode, String takerName, String takerEmail,
                                      String takerPhone, String paymentReference) {
        AssessmentTest test = assessmentTestRepository.findByTestCode(testCode)
                .orElseThrow(() -> new NoSuchElementException("Unknown testCode: " + testCode));

        String accessToken = generateAccessToken();
        TestAttempt attempt = new TestAttempt(test, takerName, takerEmail, takerPhone, paymentReference, accessToken);
        return testAttemptRepository.save(attempt);
    }

    @Transactional
    public AttemptResultResponse submit(String accessToken, List<AnswerDto> answers) {
        TestAttempt attempt = testAttemptRepository.findByAccessToken(accessToken)
                .orElseThrow(() -> new NoSuchElementException("No attempt found for that access token"));

        if (attempt.getStatus() == AttemptStatus.SUBMITTED) {
            throw new IllegalStateException("This attempt has already been submitted (single-use).");
        }

        AssessmentTest test = attempt.getAssessmentTest();
        List<Question> questions = test.getQuestions();


        // --- Fix 1: reject duplicate question IDs before touching the DB ---
        Set<String> submittedIds = answers.stream()
                .map(AnswerDto::questionId)
                .collect(Collectors.toSet());

        if (submittedIds.size() != questions.size()) {
            throw new IllegalArgumentException(
                    "Answers must cover every question exactly once. Expected "
                            + questions.size() + " distinct question IDs, got " + submittedIds.size() + ".");
        }

        Map<String, Question> questionById = questions.stream()
                .collect(Collectors.toMap(Question::getId, q -> q));

        if (answers.size() != questions.size()) {
            throw new IllegalArgumentException("Expected " + questions.size() + " answers, got " + answers.size());
        }

        for (AnswerDto answer : answers) {
            Question question = questionById.get(answer.questionId());
            if (question == null) {
                throw new IllegalArgumentException("Question " + answer.questionId() + " does not belong to this test");
            }
            int storedValue;
            if (test.getScoringStrategy() == ScoringStrategyType.BINARY_CORRECT_COUNT) {
                Integer correctIdx = question.getCorrectOptionIndex();
                storedValue = (correctIdx != null && answer.value() == correctIdx) ? 1 : 0;
            } else {
                storedValue = answer.value();
            }

            attemptResponseRepository.save(new AttemptResponse(attempt, question, storedValue));
        }

        List<AttemptResponse> savedResponses = attemptResponseRepository.findByTestAttemptId(attempt.getId());

        ScoringStrategy strategy = scoringStrategyResolver.resolve(test.getScoringStrategy());
        List<DimensionScore> scores = strategy.score(questions, savedResponses, test.getScaleMinValue(), test.getScaleMaxValue());

        for (DimensionScore score : scores) {
            attemptResultRepository.save(new AttemptResult(
                    attempt, score.dimension(), score.rawScore(), score.maxPossible(), score.percentage()));
        }

        attempt.setStatus(AttemptStatus.SUBMITTED);
        attempt.setSubmittedAt(java.time.Instant.now());
        testAttemptRepository.save(attempt);

        return buildResultResponse(test, scores);
    }

    @Transactional(readOnly = true)
    public AttemptResultResponse getResults(String accessToken) {
        TestAttempt attempt = testAttemptRepository.findByAccessToken(accessToken)
                .orElseThrow(() -> new NoSuchElementException("No attempt found for that access token"));

        if (attempt.getStatus() != AttemptStatus.SUBMITTED) {
            throw new IllegalStateException("This attempt has not been submitted yet.");
        }

        List<DimensionScore> scores = attemptResultRepository.findByTestAttemptId(attempt.getId()).stream()
                .map(r -> new DimensionScore(r.getDimension(), r.getRawScore(), r.getMaxPossible()))
                .toList();

        return buildResultResponse(attempt.getAssessmentTest(), scores);
    }

    private AttemptResultResponse buildResultResponse(AssessmentTest test, List<DimensionScore> scores) {
        List<AttemptResultResponse.DimensionResultDto> dimensionDtos = scores.stream()
                .map(s -> new AttemptResultResponse.DimensionResultDto(s.dimension(), s.rawScore(), s.maxPossible(), s.percentage()))
                .toList();

        // Single-dimension tests (Introvert/Extrovert) and multi-dimension tests both go through
        // the same spectrum formatter -- topN just ends up being the whole list when there's only
        // one dimension. See SingleScaleSplitFormatter for the dedicated 65/35-style display
        // transform, which the web/presentation layer can apply on top of this response.
        SpectrumResult spectrum = spectrumBlendFormatter.format(scores, TOP_N_FOR_SPECTRUM);

        String pathwayRoute = pathwayRoutingResolver
                .resolve(test.getPathwayRoutingJson(), spectrum.topDimensions())
                .orElse(null);

        return new AttemptResultResponse(
                test.getTestCode(), test.getTestName(), dimensionDtos, spectrum.topDimensions(), pathwayRoute);
    }

    @Transactional(readOnly = true)
    public TestTakingSessionDto getSessionForTaking(String accessToken) {
        TestAttempt attempt = testAttemptRepository.findByAccessToken(accessToken)
                .orElseThrow(() -> new NoSuchElementException("No attempt found for that access token"));

        if (attempt.getStatus() == AttemptStatus.SUBMITTED) {
            throw new IllegalStateException(
                    "This attempt has already been submitted. Visit your results page instead.");
        }
        if (attempt.getStatus() == AttemptStatus.EXPIRED) {
            throw new IllegalStateException(
                    "This attempt link has expired. Please contact Dr. Robert Wafula for a new one.");
        }

        AssessmentTest test = attempt.getAssessmentTest();

        List<TestTakingSessionDto.QuestionDto> questions = test.getQuestions().stream()
                .map(q -> {
                    // promptContent carries whichever of the three sources this question
                    // actually uses: the reasoning prompt SVG, the reasoning prompt text,
                    // or the Likert-style plain prompt.
                    String promptContent;
                    if (q.getPromptType() == null) {
                        promptContent = q.getPrompt();               // Likert
                    } else if ("image".equals(q.getPromptType())) {
                        promptContent = q.getPromptSvg();            // reasoning, visual
                    } else {
                        promptContent = q.getPromptText();           // reasoning, verbal/numerical/logical
                    }

                    List<TestTakingSessionDto.OptionDto> options = q.getOptions().stream()
                            .map(o -> new TestTakingSessionDto.OptionDto(
                                    o.getOptionLetter(),
                                    o.getContentType(),
                                    "image".equals(o.getContentType())
                                            ? o.getSvgContent()
                                            : o.getTextContent()))
                            .toList();

                    return new TestTakingSessionDto.QuestionDto(
                            q.getId(),
                            q.getItemOrder(),
                            q.getPromptType(),
                            promptContent,
                            q.getOptionType(),
                            q.getOptionCount() == null ? 0 : q.getOptionCount(),
                            options);
                })
                .toList();

        // Scale options at the top level are only meaningful for Likert-style tests.
        // Reasoning questions carry their own per-question options (above), so this
        // list is empty for binary tests.
        List<TestTakingSessionDto.ScaleOptionDto> scaleOptions = test.getScoringStrategy()
                == ScoringStrategyType.BINARY_CORRECT_COUNT
                ? List.of()
                : parseScaleOptions(test.getResponseScaleJson());

        return new TestTakingSessionDto(
                test.getTestCode(),
                test.getTestName(),
                test.getDescription(),
                test.getInstructionText(),
                test.getScaleMinValue(),
                test.getScaleMaxValue(),
                scaleOptions,
                questions);
    }


    private List<TestTakingSessionDto.ScaleOptionDto> parseScaleOptions(String responseScaleJson) {
        try {
            var root = objectMapper.readTree(responseScaleJson);
            var values = root.get("values");
            var labels = root.get("labels");
            List<TestTakingSessionDto.ScaleOptionDto> options = new java.util.ArrayList<>();
            for (int i = 0; i < values.size(); i++) {
                options.add(new TestTakingSessionDto.ScaleOptionDto(
                        values.get(i).asInt(), labels.get(i).asText()));
            }
            return options;
        } catch (Exception e) {
            throw new IllegalStateException("Malformed responseScaleJson: " + e.getMessage(), e);
        }
    }

    private String generateAccessToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static final java.util.List<String> BUNDLE_TEST_CODES = java.util.List.of(
            "TEMPERAMENT_CBE_ORIGINAL_24",
            "CAREER_RIASEC_HYBRID_18",
            "IPIP_EXTRAVERSION_20",
            "REASONING_MIXED_44"
    );

    @Transactional
    public String createBundle(String takerName, String takerEmail,
                               String takerPhone, String paymentReference) {
        String bundleToken = generateAccessToken();

        for (String testCode : BUNDLE_TEST_CODES) {
            AssessmentTest test = assessmentTestRepository.findByTestCode(testCode)
                    .orElseThrow(() -> new NoSuchElementException(
                            "Bundle references unknown testCode: " + testCode));

            String accessToken = generateAccessToken();
            TestAttempt attempt = new TestAttempt(
                    test, takerName, takerEmail, takerPhone,
                    paymentReference + "-" + testCode,   // unique per attempt
                    accessToken);
            attempt.setBundleToken(bundleToken);
            testAttemptRepository.save(attempt);
        }

        log.info("Created bundle {} with {} attempts (taker: {})",
                bundleToken, BUNDLE_TEST_CODES.size(), takerEmail);
        return bundleToken;
    }

    @Transactional(readOnly = true)
    public List<TestAttempt> getBundleAttempts(String bundleToken) {
        List<TestAttempt> attempts = testAttemptRepository.findByBundleToken(bundleToken);
        if (attempts.isEmpty()) {
            throw new NoSuchElementException("No bundle found for that token");
        }
        return attempts;
    }

    @Transactional(readOnly = true)
    public AssessmentReportDto getReport(String accessToken) {
        AttemptResultResponse result = getResults(accessToken);

        String testCode = result.testCode();
        String hollandCode = null;
        String dominantTemperament = null;
        String assignedPathwayStream = null;

        if (testCode != null && testCode.startsWith("CAREER")) {
            hollandCode = toHollandCode(result.topDimensions());
            assignedPathwayStream = result.pathwayRoute();
        } else if (testCode != null && testCode.startsWith("TEMPERAMENT")) {
            dominantTemperament = toDisplayTemperament(result.topDimensions());
        }
        // IPIP and Cognitive leave all three null -- template renders "—" via its fallbacks

        return new AssessmentReportDto(
                testCode,
                result.testName(),
                hollandCode,
                dominantTemperament,
                assignedPathwayStream,
                result.dimensions(),
                result.topDimensions());
    }

    private String toHollandCode(List<String> topDimensions) {
        if (topDimensions == null || topDimensions.isEmpty()) return null;
        return topDimensions.stream()
                .map(d -> d.substring(0, 1))
                .collect(java.util.stream.Collectors.joining("-"));
    }

    private String toDisplayTemperament(List<String> topDimensions) {
        if (topDimensions == null || topDimensions.isEmpty()) return null;
        String first = topDimensions.get(0);
        return first.charAt(0) + first.substring(1).toLowerCase();
    }

    @Transactional(readOnly = true)
    public TestAttempt getAttemptForNotification(String accessToken) {
        return testAttemptRepository.findByAccessToken(accessToken)
                .orElseThrow(() -> new NoSuchElementException(
                        "No attempt found for that access token"));
    }
}