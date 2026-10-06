package com.website.drrobertwebsite.repository;

import com.website.drrobertwebsite.entity.AssessmentTest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AssessmentTestRepository extends JpaRepository<AssessmentTest, String> {
    Optional<AssessmentTest> findByTestCode(String testCode);
}
