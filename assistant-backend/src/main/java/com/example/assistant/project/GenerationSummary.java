package com.example.assistant.project;

import java.util.List;

public record GenerationSummary(
        Long projectId,
        int endpointCount,
        int generatedCount,
        int validCount,
        int invalidCount,
        List<String> failures
) {
}
