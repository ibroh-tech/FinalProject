package com.example.assistant.testcase;

import java.time.Instant;

import com.fasterxml.jackson.databind.JsonNode;

public record TestCaseResponse(
        Long id,
        Long projectId,
        String testName,
        String method,
        String endpoint,
        TestCategory category,
        TestOrigin origin,
        ValidationStatus validationStatus,
        String validationReason,
        ReviewStatus reviewStatus,
        JsonNode definition,
        String promptVersion,
        Instant createdAt
) {
}
