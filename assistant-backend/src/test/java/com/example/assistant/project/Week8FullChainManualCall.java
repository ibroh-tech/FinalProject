package com.example.assistant.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.example.assistant.testcase.ReviewStatus;
import com.example.assistant.testcase.TestCaseResponse;
import com.example.assistant.testcase.ValidationStatus;

/**
 * Live Week 8 verification: upload a small spec, generate through REST with Gemini,
 * validate/persist the definitions, list them, and approve a valid test.
 * Class name intentionally does not match Surefire's "*Test" pattern.
 *
 *   mvn -Dtest=Week8FullChainManualCall test
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Tag("manual")
@EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY", matches = ".+")
class Week8FullChainManualCall {

    private static final String MINI_SPEC = """
            {
              "openapi": "3.0.1",
              "info": {"title": "Week 8 live API", "version": "1.0.0"},
              "paths": {
                "/api/users": {
                  "post": {
                    "requestBody": {
                      "required": true,
                      "content": {
                        "application/json": {
                          "schema": {
                            "type": "object",
                            "required": ["name", "email", "age"],
                            "properties": {
                              "name": {"type": "string"},
                              "email": {"type": "string"},
                              "age": {"type": "integer"}
                            }
                          }
                        }
                      }
                    },
                    "responses": {
                      "201": {"description": "created"},
                      "400": {"description": "bad request"},
                      "409": {"description": "conflict"}
                    }
                  }
                },
                "/api/products": {
                  "post": {
                    "requestBody": {
                      "required": true,
                      "content": {
                        "application/json": {
                          "schema": {
                            "type": "object",
                            "required": ["name", "price", "stock"],
                            "properties": {
                              "name": {"type": "string"},
                              "description": {"type": "string"},
                              "price": {"type": "number"},
                              "stock": {"type": "integer"}
                            }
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

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void liveRestChainGeneratesValidatesStoresListsAndReviews() {
        Long projectId = createProject();
        uploadSpecification(projectId);

        ResponseEntity<GenerationSummary> generated = restTemplate.postForEntity(
                "/api/projects/" + projectId + "/generate", null, GenerationSummary.class);

        assertEquals(HttpStatus.OK, generated.getStatusCode());
        assertNotNull(generated.getBody());
        GenerationSummary summary = generated.getBody();
        System.out.println("Generation summary: " + summary);
        assertEquals(2, summary.endpointCount());
        assertTrue(summary.generatedCount() > 0);
        assertTrue(summary.validCount() > 0);
        assertTrue(summary.failures().isEmpty(), "Unexpected generation failures: " + summary.failures());

        List<TestCaseResponse> tests = listTests(projectId);
        assertFalse(tests.isEmpty());
        assertTrue(tests.stream().anyMatch(test -> test.validationStatus() == ValidationStatus.VALID));

        if (summary.invalidCount() > 0) {
            Optional<TestCaseResponse> invalid = tests.stream()
                    .filter(test -> test.validationStatus() == ValidationStatus.INVALID)
                    .findFirst();
            assertTrue(invalid.isPresent());
            assertNotNull(invalid.get().validationReason());
            assertFalse(invalid.get().validationReason().isBlank());
        }

        TestCaseResponse valid = tests.stream()
                .filter(test -> test.validationStatus() == ValidationStatus.VALID)
                .findFirst()
                .orElseThrow();

        ResponseEntity<TestCaseResponse> reviewed = restTemplate.exchange(
                "/api/tests/" + valid.id() + "/review",
                HttpMethod.PUT,
                new HttpEntity<>(Map.of("reviewStatus", "APPROVED"), jsonHeaders()),
                TestCaseResponse.class);

        assertEquals(HttpStatus.OK, reviewed.getStatusCode());
        assertNotNull(reviewed.getBody());
        assertEquals(ReviewStatus.APPROVED, reviewed.getBody().reviewStatus());
    }

    private Long createProject() {
        ResponseEntity<ProjectResponse> response = restTemplate.postForEntity(
                "/api/projects",
                new HttpEntity<>(Map.of(
                        "name", "Week 8 live " + System.currentTimeMillis(),
                        "description", "Live full-chain verification"), jsonHeaders()),
                ProjectResponse.class);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody().id();
    }

    private void uploadSpecification(Long projectId) {
        ResponseEntity<SpecificationUploadResponse> response = restTemplate.postForEntity(
                "/api/projects/" + projectId + "/specification",
                new HttpEntity<>(MINI_SPEC, jsonHeaders()),
                SpecificationUploadResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(2, response.getBody().endpointCount());
    }

    private List<TestCaseResponse> listTests(Long projectId) {
        ResponseEntity<List<TestCaseResponse>> response = restTemplate.exchange(
                "/api/projects/" + projectId + "/tests",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                });
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private static HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}
