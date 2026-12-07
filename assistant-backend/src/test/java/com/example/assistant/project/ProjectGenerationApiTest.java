package com.example.assistant.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import org.springframework.test.context.ActiveProfiles;

import com.example.assistant.endpoint.ApiEndpointRepository;
import com.example.assistant.generation.TestGenerationRepository;
import com.example.assistant.testcase.ReviewRequest;
import com.example.assistant.testcase.ReviewStatus;
import com.example.assistant.testcase.TestCase;
import com.example.assistant.testcase.TestCaseRepository;
import com.example.assistant.testcase.TestCaseResponse;
import com.example.assistant.testcase.TestCategory;
import com.example.assistant.testcase.TestOrigin;
import com.example.assistant.testcase.ValidationStatus;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("mock-ai")
class ProjectGenerationApiTest {

    private static final String MINI_SPEC = """
            {
              "openapi": "3.0.1",
              "info": {"title": "Mini API", "version": "1.0.0"},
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
                }
              }
            }
            """;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ApiEndpointRepository apiEndpointRepository;

    @Autowired
    private TestCaseRepository testCaseRepository;

    @Autowired
    private TestGenerationRepository testGenerationRepository;

    @BeforeEach
    void setUp() {
        cleanDatabase();
    }

    @AfterEach
    void cleanUp() {
        cleanDatabase();
    }

    @Test
    void fullRestChainGeneratesValidatesAndReviewsTest() {
        Long projectId = createProject();
        uploadSpecification(projectId);

        ResponseEntity<GenerationSummary> generated = restTemplate.postForEntity(
                "/api/projects/" + projectId + "/generate", null, GenerationSummary.class);

        assertEquals(HttpStatus.OK, generated.getStatusCode());
        assertNotNull(generated.getBody());
        assertEquals(1, generated.getBody().endpointCount());
        assertEquals(1, generated.getBody().generatedCount());
        assertEquals(1, generated.getBody().validCount());
        assertEquals(0, generated.getBody().invalidCount());
        assertTrue(generated.getBody().failures().isEmpty());

        List<TestCaseResponse> tests = listTests(projectId);
        assertEquals(1, tests.size());
        TestCaseResponse test = tests.get(0);
        assertEquals(ValidationStatus.VALID, test.validationStatus());
        assertEquals(ReviewStatus.PENDING, test.reviewStatus());
        assertEquals(null, test.validationReason());
        assertEquals("Reject invalid email", test.testName());
        assertNotNull(test.definition());

        TestCaseResponse reviewed = review(test.id(), ReviewStatus.APPROVED);
        assertEquals(ReviewStatus.APPROVED, reviewed.reviewStatus());

        assertEquals(ReviewStatus.APPROVED, listTests(projectId).get(0).reviewStatus());
    }

    @Test
    void generateWithoutEndpointsReturns400() {
        Long projectId = createProject();

        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/projects/" + projectId + "/generate", null, String.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void invalidTestIsKeptWithReasonAndCannotBeApproved() {
        Project project = projectRepository.save(
                new Project("Invalid review", "Validation test", Instant.now()));
        TestCase invalid = testCaseRepository.save(new TestCase(
                project,
                "Wrong status",
                "POST",
                "/api/users",
                TestCategory.NEGATIVE,
                TestOrigin.CLOUD_AI,
                ValidationStatus.INVALID,
                "Expected status 500 is not documented for POST /api/users",
                ReviewStatus.PENDING,
                "{\"testName\":\"Wrong status\",\"method\":\"POST\",\"endpoint\":\"/api/users\",\"expectedStatus\":500}",
                "v1",
                Instant.now()));

        List<TestCaseResponse> tests = listTests(project.getId());
        assertEquals(1, tests.size());
        assertEquals(ValidationStatus.INVALID, tests.get(0).validationStatus());
        assertTrue(tests.get(0).validationReason().contains("not documented"));

        ResponseEntity<String> approve = restTemplate.exchange(
                "/api/tests/" + invalid.getId() + "/review",
                HttpMethod.PUT,
                new HttpEntity<>(Map.of("reviewStatus", "APPROVED"), jsonHeaders()),
                String.class);
        assertEquals(HttpStatus.CONFLICT, approve.getStatusCode());

        TestCaseResponse rejected = review(invalid.getId(), ReviewStatus.REJECTED);
        assertEquals(ReviewStatus.REJECTED, rejected.reviewStatus());
    }

    private Long createProject() {
        ResponseEntity<ProjectResponse> response = restTemplate.postForEntity(
                "/api/projects",
                new HttpEntity<>(Map.of("name", "Week 8 project", "description", "REST chain test"),
                        jsonHeaders()),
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
        assertEquals(1, response.getBody().endpointCount());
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

    private TestCaseResponse review(Long testId, ReviewStatus status) {
        ResponseEntity<TestCaseResponse> response = restTemplate.exchange(
                "/api/tests/" + testId + "/review",
                HttpMethod.PUT,
                new HttpEntity<>(Map.of("reviewStatus", status.name()), jsonHeaders()),
                TestCaseResponse.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private static HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private void cleanDatabase() {
        testCaseRepository.deleteAll();
        testGenerationRepository.deleteAll();
        apiEndpointRepository.deleteAll();
        projectRepository.deleteAll();
    }
}
