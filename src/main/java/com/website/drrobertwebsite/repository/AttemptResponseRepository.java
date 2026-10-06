package com.website.drrobertwebsite.repository;

import com.website.drrobertwebsite.entity.AttemptResponse;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AttemptResponseRepository extends JpaRepository<AttemptResponse, String> {
    List<AttemptResponse> findByTestAttemptId(String testAttemptId);
}
