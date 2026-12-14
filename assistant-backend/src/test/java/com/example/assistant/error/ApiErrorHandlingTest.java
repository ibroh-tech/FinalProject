package com.example.assistant.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.example.assistant.endpoint.ApiEndpointRepository;
import com.example.assistant.evaluation.EvaluationReportRepository;
import com.example.assistant.execution.TestExecutionRepository;
import com.example.assistant.generation.TestGenerationRepository;
import com.example.assistant.project.Project;
import com.example.assistant.project.ProjectRepository;
import com.example.assistant.testcase.TestCaseRepository;

/**
 * Week 14: every API failure must carry a readable message so the dashboard can explain it.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@SuppressWarnings("unchecked")
class ApiErrorHandlingTest {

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

    @Autowired
    private TestExecutionRepository testExecutionRepository;

    @Autowired
    private EvaluationReportRepository evaluationReportRepository;

    @BeforeEach
    void setUp() {
        cleanDatabase();
    }

    @AfterEach
    void cleanUp() {
        cleanDatabase();
    }

    @Test
    void unknownProjectReturnsReadableNotFound() {
        ResponseEntity<Map<String, Object>> response = restTemplate.getForEntity(
                "/api/projects/999999", (Class<Map<String, Object>>) (Class<?>) Map.class);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        assertEquals(404, body.get("status"));
        assertEquals("Not Found", body.get("error"));
        assertEquals("Project not found: 999999", body.get("message"));
        assertEquals("/api/projects/999999", body.get("path"));
    }

    @Test
    void blankProjectNameReturnsFieldDetails() {
        ResponseEntity<Map<String, Object>> response = restTemplate.postForEntity(
                "/api/projects",
                new HttpEntity<>(Map.of("name", "   "), jsonHeaders()),
                (Class<Map<String, Object>>) (Class<?>) Map.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        Map<String, Object> body = response.getBody();
        assertNotNull(body);
        String message = (String) body.get("message");
        assertTrue(message.contains("name"), message);
        List<String> details = (List<String>) body.get("details");
        assertTrue(details.stream().anyMatch(detail -> detail.contains("must not be blank")));
    }

    @Test
    void malformedJsonReturnsReadableBadRequest() {
        ResponseEntity<Map<String, Object>> response = restTemplate.postForEntity(
                "/api/projects",
                new HttpEntity<>("{\"name\": ", jsonHeaders()),
                (Class<Map<String, Object>>) (Class<?>) Map.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(((String) response.getBody().get("message")).contains("not valid JSON"));
    }

    @Test
    void invalidSpecificationReturnsReadableBadRequest() {
        Project project = projectRepository.save(
                new Project("Invalid specification", "Error handling test", Instant.now()));

        ResponseEntity<Map<String, Object>> response = restTemplate.postForEntity(
                "/api/projects/" + project.getId() + "/specification",
                new HttpEntity<>("{\"openapi\": \"3.0.1\", \"info\": {\"title\": \"Empty\"}}", jsonHeaders()),
                (Class<Map<String, Object>>) (Class<?>) Map.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        String message = (String) response.getBody().get("message");
        assertFalse(message.isBlank());
    }

    @Test
    void executeWithoutApprovedTestsReturnsReadableBadRequest() {
        Project project = projectRepository.save(
                new Project("No tests", "Error handling test", Instant.now()));

        ResponseEntity<Map<String, Object>> response = restTemplate.postForEntity(
                "/api/projects/" + project.getId() + "/execute",
                null,
                (Class<Map<String, Object>>) (Class<?>) Map.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(((String) response.getBody().get("message")).contains("no approved valid tests"));
    }

    @Test
    void nonNumericProjectIdReturnsReadableBadRequest() {
        ResponseEntity<Map<String, Object>> response = restTemplate.getForEntity(
                "/api/projects/not-a-number", (Class<Map<String, Object>>) (Class<?>) Map.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(((String) response.getBody().get("message")).contains("not-a-number"));
    }

    @Test
    void unknownRouteReturnsJsonNotFound() {
        ResponseEntity<Map<String, Object>> response = restTemplate.getForEntity(
                "/api/does-not-exist", (Class<Map<String, Object>>) (Class<?>) Map.class);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(((String) response.getBody().get("message")).contains("/api/does-not-exist"));
    }

    private static HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private void cleanDatabase() {
        evaluationReportRepository.deleteAll();
        testExecutionRepository.deleteAll();
        testCaseRepository.deleteAll();
        testGenerationRepository.deleteAll();
        apiEndpointRepository.deleteAll();
        projectRepository.deleteAll();
    }
}
