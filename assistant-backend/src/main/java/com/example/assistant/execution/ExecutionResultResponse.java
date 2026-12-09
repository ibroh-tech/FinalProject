package com.example.assistant.execution;

import java.time.Instant;

import com.fasterxml.jackson.databind.JsonNode;

public record ExecutionResultResponse(
        Long executionId,
        String runId,
        Long testCaseId,
        String testName,
        String method,
        String endpoint,
        int expectedStatus,
        Integer actualStatus,
        ExecutionResult result,
        long durationMs,
        String errorMessage,
        Instant executedAt
) {
}
