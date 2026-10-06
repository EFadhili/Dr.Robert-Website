package com.website.drrobertwebsite.repository;

import com.website.drrobertwebsite.entity.AttemptResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AttemptResultRepository extends JpaRepository<AttemptResult, String> {
    List<AttemptResult> findByTestAttemptId(String testAttemptId);
}
