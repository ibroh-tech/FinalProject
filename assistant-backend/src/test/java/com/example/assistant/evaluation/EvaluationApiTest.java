package com.example.assistant.evaluation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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

import com.example.assistant.endpoint.ApiEndpointRepository;
import com.example.assistant.execution.TestExecutionRepository;
import com.example.assistant.generation.TestGenerationRepository;
import com.example.assistant.project.Project;
import com.example.assistant.project.ProjectRepository;
import com.example.assistant.testcase.ReviewStatus;
import com.example.assistant.testcase.TestCase;
import com.example.assistant.testcase.TestCaseRepository;
import com.example.assistant.testcase.TestCategory;
import com.example.assistant.testcase.TestOrigin;
import com.example.assistant.testcase.ValidationStatus;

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

    @Test
    void storesMutationAndDefectMetricsWithoutGeneratedTests() {
        Project project = projectRepository.save(
                new Project("Manual metrics", "Mutation and defect metrics", Instant.now()));

        ResponseEntity<EvaluationReportResponse> saved = restTemplate.postForEntity(
                "/api/projects/" + project.getId() + "/evaluation",
                new HttpEntity<>(new CoverageReportRequest(
                        EvaluationApproach.MANUAL, 327, 20, 37, 10, 43, 48, 6, 6), jsonHeaders()),
                EvaluationReportResponse.class);

        assertEquals(HttpStatus.OK, saved.getStatusCode());
        EvaluationReportResponse body = saved.getBody();
        assertNotNull(body);
        assertEquals(94.24, body.lineCoverage(), 0.001);
        assertEquals(78.72, body.branchCoverage(), 0.001);
        assertEquals(43, body.mutationKilled());
        assertEquals(48, body.mutationTotal());
        assertEquals(89.58, body.mutationScore(), 0.001);
        assertEquals(6, body.defectsDetected());
        assertEquals(6, body.defectsTotal());
        assertNull(body.generatedTests());
        assertNull(body.validTests());
        assertNull(body.validityRate());
    }

    @Test
    void derivesValidityRateFromGeneratedTests() {
        Project project = projectRepository.save(
                new Project("AI metrics", "Validity rate", Instant.now()));
        testCaseRepository.save(new TestCase(
                project, "Valid user", "POST", "/api/users", TestCategory.POSITIVE,
                TestOrigin.CLOUD_AI, ValidationStatus.VALID, null, ReviewStatus.PENDING,
                "{\"testName\":\"Valid user\",\"method\":\"POST\",\"endpoint\":\"/api/users\",\"expectedStatus\":201}",
                "v1", Instant.now()));
        testCaseRepository.save(new TestCase(
                project, "Unknown status", "POST", "/api/users", TestCategory.NEGATIVE,
                TestOrigin.CLOUD_AI, ValidationStatus.INVALID,
                "Expected status 500 is not documented for POST /api/users",
                ReviewStatus.PENDING,
                "{\"testName\":\"Unknown status\",\"method\":\"POST\",\"endpoint\":\"/api/users\",\"expectedStatus\":500}",
                "v1", Instant.now()));

        ResponseEntity<EvaluationReportResponse> saved = restTemplate.postForEntity(
                "/api/projects/" + project.getId() + "/evaluation",
                new HttpEntity<>(new CoverageReportRequest(
                        EvaluationApproach.CLOUD_AI, 110, 237, 3, 44, null, null, 1, 6), jsonHeaders()),
                EvaluationReportResponse.class);

        assertEquals(HttpStatus.OK, saved.getStatusCode());
        EvaluationReportResponse body = saved.getBody();
        assertNotNull(body);
        assertNull(body.mutationScore());
        assertEquals(2, body.generatedTests());
        assertEquals(1, body.validTests());
        assertEquals(50.0, body.validityRate(), 0.001);
        assertEquals(1, body.defectsDetected());
        assertEquals(6, body.defectsTotal());
    }

    @Test
    void mismatchedMutationCountsReturnReadableBadRequest() {
        Project project = projectRepository.save(
                new Project("Bad metrics", "Validation of metric payloads", Instant.now()));

        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/projects/" + project.getId() + "/evaluation",
                new HttpEntity<>(new CoverageReportRequest(
                        EvaluationApproach.MANUAL, 10, 0, 0, 0, 5, null, null, null), jsonHeaders()),
                String.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains(
                "mutationKilled and mutationTotal must be provided together"));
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
