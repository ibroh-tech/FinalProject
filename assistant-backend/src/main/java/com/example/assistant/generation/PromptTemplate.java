package com.example.assistant.generation;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.example.assistant.analyzer.EndpointInfo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class PromptTemplate {

    public static final String VERSION = "v1";
    private static final String TEMPLATE_PATH = "prompts/v1/generate-tests.txt";

    private final String template;
    private final ObjectMapper objectMapper;

    public PromptTemplate(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.template = loadTemplate();
    }

    public String version() {
        return VERSION;
    }

    public String render(EndpointInfo endpoint) {
        String parameters = writeJson(endpoint.parameters());
        String requestSchema = endpoint.requestSchema() == null
                ? "none"
                : writeJson(endpoint.requestSchema());
        String requiredFields = endpoint.requiredFields().isEmpty()
                ? "none"
                : String.join(", ", endpoint.requiredFields());
        String responseStatuses = endpoint.responseStatuses().stream()
                .map(String::valueOf)
                .collect(Collectors.joining(", "));

        return template
                .replace("{{METHOD}}", endpoint.method())
                .replace("{{PATH}}", endpoint.path())
                .replace("{{PARAMETERS}}", parameters)
                .replace("{{REQUEST_SCHEMA}}", requestSchema)
                .replace("{{REQUIRED_FIELDS}}", requiredFields)
                .replace("{{RESPONSE_STATUSES}}", responseStatuses);
    }

    private String loadTemplate() {
        try (InputStream input = new ClassPathResource(TEMPLATE_PATH).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load " + TEMPLATE_PATH, exception);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not render the prompt", exception);
        }
    }
}
