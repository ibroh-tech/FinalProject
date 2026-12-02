package com.example.assistant.analyzer;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;

public record EndpointInfo(
        String method,
        String path,
        List<EndpointParameter> parameters,
        JsonNode requestSchema,
        List<String> requiredFields,
        List<Integer> responseStatuses
) {

    public EndpointInfo {
        parameters = parameters == null ? List.of() : List.copyOf(parameters);
        requiredFields = requiredFields == null ? List.of() : List.copyOf(requiredFields);
        responseStatuses = responseStatuses == null ? List.of() : List.copyOf(responseStatuses);
    }
}
