package com.example.assistant.analyzer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class OpenApiAnalyzerTest {

    private final OpenApiAnalyzer analyzer = new OpenApiAnalyzer();

    @Test
    void parsesAllFifteenOperationsFromSampleSpecification() throws IOException {
        List<EndpointInfo> endpoints = analyzer.analyze(sampleSpecification());

        Set<String> expected = Set.of(
                "POST /api/users",
                "GET /api/users/{id}",
                "PUT /api/users/{id}",
                "DELETE /api/users/{id}",
                "POST /api/products",
                "GET /api/products/{id}",
                "PUT /api/products/{id}",
                "DELETE /api/products/{id}",
                "POST /api/orders",
                "GET /api/orders/{id}",
                "PUT /api/orders/{id}",
                "POST /api/orders/{id}/cancel",
                "POST /api/auth/register",
                "POST /api/auth/login",
                "POST /api/auth/refresh");

        assertEquals(15, endpoints.size());
        assertEquals(expected, endpoints.stream()
                .map(endpoint -> endpoint.method() + " " + endpoint.path())
                .collect(java.util.stream.Collectors.toSet()));
    }

    @Test
    void extractsRequiredFieldsAndResponseStatusesForUserCreation() throws IOException {
        EndpointInfo endpoint = find(analyzer.analyze(sampleSpecification()), "POST", "/api/users");

        assertNotNull(endpoint.requestSchema());
        assertTrue(endpoint.requestSchema().get("properties").has("name"));
        assertTrue(endpoint.requestSchema().get("properties").has("email"));
        assertTrue(endpoint.requestSchema().get("properties").has("age"));
        assertEquals(Set.of("name", "email", "age"), Set.copyOf(endpoint.requiredFields()));
        assertEquals(Set.of(201, 400, 409), Set.copyOf(endpoint.responseStatuses()));
        assertTrue(endpoint.parameters().isEmpty());
    }

    @Test
    void extractsPathParameterForGetUser() throws IOException {
        EndpointInfo endpoint = find(analyzer.analyze(sampleSpecification()), "GET", "/api/users/{id}");

        EndpointParameter id = endpoint.parameters().stream()
                .filter(parameter -> parameter.name().equals("id"))
                .findFirst()
                .orElseThrow();
        assertEquals("path", id.location());
        assertTrue(id.required());
        assertTrue(id.schemaType().startsWith("integer"));
        assertFalse(endpoint.responseStatuses().isEmpty());
    }

    @Test
    void extractsOrderRequestBodyFields() throws IOException {
        EndpointInfo endpoint = find(analyzer.analyze(sampleSpecification()), "POST", "/api/orders");

        assertEquals(Set.of("userId", "productId", "quantity"), Set.copyOf(endpoint.requiredFields()));
        assertEquals(Set.of(201, 400, 404, 409), Set.copyOf(endpoint.responseStatuses()));
    }

    @Test
    void rejectsMalformedSpecification() {
        assertThrows(InvalidSpecificationException.class, () -> analyzer.analyze("{not-json"));
        assertThrows(InvalidSpecificationException.class, () -> analyzer.analyze("  "));
    }

    @Test
    void parsesMinimalOpenApi30Specification() {
        String specification = """
                {
                  "openapi": "3.0.1",
                  "info": {"title": "minimal", "version": "1.0.0"},
                  "paths": {
                    "/api/things": {
                      "post": {
                        "requestBody": {
                          "required": true,
                          "content": {
                            "application/json": {
                              "schema": {
                                "type": "object",
                                "required": ["name"],
                                "properties": {"name": {"type": "string"}}
                              }
                            }
                          }
                        },
                        "responses": {
                          "201": {"description": "created"},
                          "400": {"description": "bad request"}
                        }
                      }
                    }
                  }
                }
                """;

        List<EndpointInfo> endpoints = analyzer.analyze(specification);

        assertEquals(1, endpoints.size());
        EndpointInfo endpoint = endpoints.get(0);
        assertEquals("POST", endpoint.method());
        assertEquals("/api/things", endpoint.path());
        assertEquals(Set.of("name"), Set.copyOf(endpoint.requiredFields()));
        assertEquals(Set.of(201, 400), Set.copyOf(endpoint.responseStatuses()));
        assertTrue(endpoint.requestSchema().get("properties").has("name"));
    }

    @Test
    void rejectsSpecificationWithoutOperations() {
        String emptySpec = """
                {"openapi":"3.0.1","info":{"title":"empty","version":"1.0.0"},"paths":{}}
                """;

        assertThrows(InvalidSpecificationException.class, () -> analyzer.analyze(emptySpec));
    }

    private static EndpointInfo find(List<EndpointInfo> endpoints, String method, String path) {
        return endpoints.stream()
                .filter(endpoint -> endpoint.method().equals(method) && endpoint.path().equals(path))
                .findFirst()
                .orElseThrow();
    }

    private static String sampleSpecification() throws IOException {
        Path path = Path.of("..", "docs", "openapi.json").toAbsolutePath().normalize();
        assertTrue(Files.exists(path), "Expected sample specification at " + path);
        return Files.readString(path, StandardCharsets.UTF_8);
    }
}
