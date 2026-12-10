package com.example.assistant.execution;

import java.time.Instant;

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
