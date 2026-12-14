package com.example.assistant.testcase;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TestCaseRepository extends JpaRepository<TestCase, Long> {

    List<TestCase> findByProjectIdOrderByIdAsc(Long projectId);

    List<TestCase> findByProjectIdAndReviewStatusAndValidationStatusOrderByIdAsc(
            Long projectId, ReviewStatus reviewStatus, ValidationStatus validationStatus);

    long countByProjectIdAndOrigin(Long projectId, TestOrigin origin);

    long countByProjectIdAndOriginAndValidationStatus(Long projectId, TestOrigin origin,
                                                     ValidationStatus validationStatus);
}
