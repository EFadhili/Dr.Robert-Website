package com.website.drrobertwebsite.repository;

import com.website.drrobertwebsite.entity.TestAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

public interface TestAttemptRepository extends JpaRepository<TestAttempt, String> {
    Optional<TestAttempt> findByAccessToken(String accessToken);
    List<TestAttempt> findByBundleToken(String bundleToken);
}
