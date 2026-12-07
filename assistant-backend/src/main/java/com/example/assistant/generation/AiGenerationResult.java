package com.example.assistant.generation;

public record AiGenerationResult(
        Long projectId,
        String promptVersion,
        String method,
        String path,
        int definitionCount,
        int validCount,
        int invalidCount
) {
}
