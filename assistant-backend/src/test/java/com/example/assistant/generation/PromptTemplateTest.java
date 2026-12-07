package com.example.assistant.generation;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.assistant.analyzer.EndpointInfo;
import com.example.assistant.analyzer.EndpointParameter;
import com.fasterxml.jackson.databind.ObjectMapper;

class PromptTemplateTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void rendersEndpointDetailsAndPromptRules() throws Exception {
        EndpointInfo endpoint = new EndpointInfo(
                "POST",
                "/api/users",
                List.of(new EndpointParameter("trace", "header", false, "string")),
                objectMapper.readTree("""
                        {"type":"object","properties":{"name":{"type":"string"},"email":{"type":"string"}}}
                        """),
                List.of("name", "email", "age"),
                List.of(201, 400, 409));

        String prompt = new PromptTemplate(objectMapper).render(endpoint);

        assertTrue(prompt.contains("experienced Java API tester"));
        assertTrue(prompt.contains("POST /api/users"));
        assertTrue(prompt.contains("name, email, age"));
        assertTrue(prompt.contains("201, 400, 409"));
        assertTrue(prompt.contains("\"email\""));
        assertTrue(prompt.toLowerCase().contains("missing required fields"));
        assertTrue(prompt.toLowerCase().contains("invalid formats"));
        assertTrue(prompt.toLowerCase().contains("boundary values"));
        assertTrue(prompt.toLowerCase().contains("duplicate/conflict"));
        assertTrue(prompt.contains("Never invent endpoints"));
    }
}
