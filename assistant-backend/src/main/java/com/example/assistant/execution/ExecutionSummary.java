package com.example.assistant.execution;

public record ExecutionSummary(
        Long projectId,
        String runId,
        int total,
        int passed,
        int failed,
        int invalid,
        int error,
        int skipped,
        long durationMs
) {
}
