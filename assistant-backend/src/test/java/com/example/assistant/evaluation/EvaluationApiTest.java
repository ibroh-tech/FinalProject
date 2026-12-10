package com.example.assistant.evaluation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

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

import com.example.assistant.endpoint.ApiEndpointRepository;
import com.example.assistant.execution.TestExecutionRepository;
import com.example.assistant.generation.TestGenerationRepository;
import com.example.assistant.project.Project;
import com.example.assistant.project.ProjectRepository;
import com.example.assistant.testcase.TestCaseRepository;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EvaluationApiTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private EvaluationReportRepository reportRepository;

    @Autowired
    private TestExecutionRepository testExecutionRepository;

    @Autowired
    private TestCaseRepository testCaseRepository;

    @Autowired
    private TestGenerationRepository testGenerationRepository;

    @Autowired
    private ApiEndpointRepository apiEndpointRepository;

    @BeforeEach
    void setUp() {
        cleanDatabase();
    }

    @AfterEach
    void cleanUp() {
        cleanDatabase();
    }

    @Test
    void storesAndReturnsManualCoverage() {
        Project project = projectRepository.save(
                new Project("Evaluation test", "Coverage report", Instant.now()));

        ResponseEntity<EvaluationReportResponse> saved = restTemplate.postForEntity(
                "/api/projects/" + project.getId() + "/evaluation",
                new HttpEntity<>(Map.of(
                        "approach", "MANUAL",
                        "lineCovered", 90,
                        "lineMissed", 10,
                        "branchCovered", 8,
                        "branchMissed", 2), jsonHeaders()),
                EvaluationReportResponse.class);

        assertEquals(HttpStatus.OK, saved.getStatusCode());
        assertNotNull(saved.getBody());
        assertEquals(EvaluationApproach.MANUAL, saved.getBody().approach());
        assertEquals(90.0, saved.getBody().lineCoverage());
        assertEquals(80.0, saved.getBody().branchCoverage());

        ResponseEntity<List<EvaluationReportResponse>> list = restTemplate.exchange(
                "/api/projects/" + project.getId() + "/evaluation",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                });
        assertEquals(HttpStatus.OK, list.getStatusCode());
        assertNotNull(list.getBody());
        assertEquals(1, list.getBody().size());
    }

    @Test
    void zeroLineTotalReturns400() {
        Project project = projectRepository.save(
                new Project("Invalid coverage", "Coverage test", Instant.now()));

        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/projects/" + project.getId() + "/evaluation",
                new HttpEntity<>(Map.of(
                        "approach", "CLOUD_AI",
                        "lineCovered", 0,
                        "lineMissed", 0,
                        "branchCovered", 0,
                        "branchMissed", 0), jsonHeaders()),
                String.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    private static HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private void cleanDatabase() {
        reportRepository.deleteAll();
        testExecutionRepository.deleteAll();
        testCaseRepository.deleteAll();
        testGenerationRepository.deleteAll();
        apiEndpointRepository.deleteAll();
        projectRepository.deleteAll();
    }
}
