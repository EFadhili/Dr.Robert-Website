package com.website.drrobertwebsite.seed;

import com.website.drrobertwebsite.entity.AssessmentTest;
import com.website.drrobertwebsite.entity.Question;
import com.website.drrobertwebsite.entity.QuestionOption;
import com.website.drrobertwebsite.entity.ScoringStrategyType;
import com.website.drrobertwebsite.repository.AssessmentTestRepository;
import tools.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Component
public class TestSeedLoader implements CommandLineRunner {

    private static final Map<String, BigDecimal> PRICE_BY_TEST_CODE = Map.of(
            "TEMPERAMENT_CBE_ORIGINAL_24", BigDecimal.valueOf(500),
            "CAREER_RIASEC_HYBRID_18",     BigDecimal.valueOf(500),
            "IPIP_EXTRAVERSION_20",        BigDecimal.valueOf(500),
            "REASONING_MIXED_44",          BigDecimal.valueOf(500)
            // Bundle price lives separately, in tools.html and the /checkout BUNDLE branch.
    );

    private static final Map<String, ScoringStrategyType> STRATEGY_BY_SEED_KEY = Map.of(
            "percentage-per-dimension", ScoringStrategyType.DIMENSIONAL_PERCENTAGE,
            "single-scale-percentage",  ScoringStrategyType.DIMENSIONAL_PERCENTAGE,
            "binary-correct-count",     ScoringStrategyType.BINARY_CORRECT_COUNT
    );

    private final AssessmentTestRepository assessmentTestRepository;
    private final ObjectMapper objectMapper;

    public TestSeedLoader(AssessmentTestRepository assessmentTestRepository, ObjectMapper objectMapper) {
        this.assessmentTestRepository = assessmentTestRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void run(String... args) throws IOException {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] seedFiles = resolver.getResources("classpath:seed/*.json");

        for (Resource seedFile : seedFiles) {
            SeedFileDto dto = objectMapper.readValue(seedFile.getInputStream(), SeedFileDto.class);

            if (assessmentTestRepository.findByTestCode(dto.testCode()).isPresent()) {
                continue;
            }

            ScoringStrategyType strategyType = STRATEGY_BY_SEED_KEY.get(dto.scoringStrategy());
            if (strategyType == null) {
                throw new IllegalStateException("Unknown scoringStrategy '" + dto.scoringStrategy()
                        + "' in seed file " + seedFile.getFilename());
            }

            BigDecimal price = PRICE_BY_TEST_CODE.getOrDefault(dto.testCode(), SeedFileDto.defaultPrice());

            AssessmentTest test = new AssessmentTest(dto.testCode(), dto.testName(), strategyType, price);
            test.setDescription(dto.description());
            test.setInstructionText(dto.instructionText());

            // Scale bounds: dimensional tests carry a responseScale block; binary tests do not.
            // For binary tests we assign a synthetic 0-1 range so the entity's non-null columns
            // are satisfied -- the BinaryCorrectCountScorer never reads these values.
            int scaleMin = 0;
            int scaleMax = 1;
            if (dto.responseScale() != null && dto.responseScale().values() != null
                    && !dto.responseScale().values().isEmpty()) {
                List<Integer> scaleValues = dto.responseScale().values();
                scaleMin = scaleValues.stream().mapToInt(Integer::intValue).min().orElse(0);
                scaleMax = scaleValues.stream().mapToInt(Integer::intValue).max().orElse(1);
                test.setResponseScaleJson(objectMapper.writeValueAsString(dto.responseScale()));
            }
            test.setScaleMinValue(scaleMin);
            test.setScaleMaxValue(scaleMax);

            if (dto.pathwayRoutingGuide() != null) {
                test.setPathwayRoutingJson(objectMapper.writeValueAsString(dto.pathwayRoutingGuide()));
            }

            for (SeedFileDto.QuestionDto q : dto.questions()) {
                Question question;

                if (q.promptType() != null) {
                    // Reasoning-test item (binary, image/text). Uses the second Question
                    // constructor -- see the updated Question entity.
                    question = new Question(
                            q.order(), q.category(), q.domain(), q.difficultyTier(),
                            q.promptType(), q.promptSvg(), q.promptText(), q.optionType(),
                            q.correctOptionIndex(), q.correctOptionId(),
                            q.options() != null ? q.options().size() : q.optionCount()
                    );

                    // THIS LOOP is the actual fix: previously nothing ever read q.options() at
                    // all, so no QuestionOption rows were ever created and every answer choice
                    // rendered empty. Now each of the 6 options gets its own persisted row.
                    if (q.options() != null) {
                        for (int i = 0; i < q.options().size(); i++) {
                            SeedFileDto.OptionDto opt = q.options().get(i);
                            question.addOption(new QuestionOption(
                                    opt.id(), i, q.optionType(), opt.svg(), opt.text()));
                        }
                    }
                } else {
                    // Likert-style item (Temperament / Career / Introvert-Extrovert) -- unchanged.
                    question = new Question(
                            q.order(), q.prompt(), q.dimension(),
                            q.reverseScored() != null && q.reverseScored());
                }

                test.addQuestion(question);
            }

            assessmentTestRepository.save(test);
        }
    }
}
