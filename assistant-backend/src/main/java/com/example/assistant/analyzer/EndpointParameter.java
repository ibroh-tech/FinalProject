package com.example.assistant.analyzer;

public record EndpointParameter(
        String name,
        String location,
        boolean required,
        String schemaType
) {
}
