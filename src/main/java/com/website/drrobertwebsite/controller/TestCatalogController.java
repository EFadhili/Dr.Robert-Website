package com.website.drrobertwebsite.controller;

import com.website.drrobertwebsite.entity.AssessmentTest;
import com.website.drrobertwebsite.repository.AssessmentTestRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Read-only catalog endpoints. Deliberately does NOT expose which items are reverse-scored or
 * their dimension mapping in the question list response below, since that would let a
 * motivated test-taker game their result -- {@code reverseScored} and {@code dimension} are
 * internal scoring metadata, not something the frontend needs to render a question.
 */
@RestController
@RequestMapping("/api/tests")
public class TestCatalogController {

    private final AssessmentTestRepository assessmentTestRepository;

    public TestCatalogController(AssessmentTestRepository assessmentTestRepository) {
        this.assessmentTestRepository = assessmentTestRepository;
    }

    public record TestSummaryDto(String testCode, String testName, String description, BigDecimal priceKes) {
    }

    public record TestDetailDto(String testCode, String testName, String description,
                                 String instructionText, String responseScaleJson,
                                 BigDecimal priceKes, List<QuestionDto> questions) {
    }

    public record QuestionDto(String id, int order, String prompt) {
    }

    @GetMapping
    public List<TestSummaryDto> listActiveTests() {
        return assessmentTestRepository.findAll().stream()
                .filter(AssessmentTest::isActive)
                .map(t -> new TestSummaryDto(t.getTestCode(), t.getTestName(), t.getDescription(), t.getPriceKes()))
                .toList();
    }

    @GetMapping("/{testCode}")
    public ResponseEntity<TestDetailDto> getTest(@PathVariable String testCode) {
        AssessmentTest test = assessmentTestRepository.findByTestCode(testCode)
                .orElseThrow(() -> new NoSuchElementException("Unknown testCode: " + testCode));

        List<QuestionDto> questions = test.getQuestions().stream()
                .map(q -> new QuestionDto(q.getId(), q.getItemOrder(), q.getPrompt()))
                .toList();

        return ResponseEntity.ok(new TestDetailDto(
                test.getTestCode(), test.getTestName(), test.getDescription(),
                test.getInstructionText(), test.getResponseScaleJson(), test.getPriceKes(), questions));
    }
}
