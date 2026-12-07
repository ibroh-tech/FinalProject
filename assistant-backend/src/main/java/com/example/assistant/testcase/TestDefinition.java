package com.example.assistant.testcase;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TestDefinition(
        String testName,
        String description,
        String method,
        String endpoint,
        JsonNode requestBody,
        Integer expectedStatus,
        TestCategory category
) {
}
