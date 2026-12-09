package com.example.assistant.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.example.assistant.project.Project;
import com.example.assistant.project.ProjectRepository;
import com.example.assistant.project.ProjectService;
import com.example.assistant.testcase.ReviewStatus;
import com.example.assistant.testcase.TestCase;
import com.example.assistant.testcase.TestCaseRepository;
import com.example.assistant.testcase.TestCategory;
import com.example.assistant.testcase.TestOrigin;
import com.example.assistant.testcase.ValidationStatus;

/**
 * Live Week 9 execution check against the real sample-api on localhost:8080.
 * The class name does not match Surefire's "*Test" pattern, so it is not in the normal suite.
 *
 *   mvn -Dtest=Week9ExecutionManualCall test
 *
 * Start sample-api before running this class.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class Week9ExecutionManualCall {

    private static final String MINI_SPEC = """
            {
              "openapi": "3.0.1",
              "info": {"title": "Week 9 execution API", "version": "1.0.0"},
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
    private ProjectService projectService;

    @Autowired
    private TestCaseRepository testCaseRepository;

    @Autowired
    private TestExecutionRepository testExecutionRepository;

    @Test
    void liveExecutionShowsPassFailAndIsRepeatable() {
        Project project = projectRepository.save(
                new Project("Week 9 live " + System.currentTimeMillis(),
                        "Live execution against sample-api", Instant.now()));
        projectService.uploadSpecification(project.getId(), MINI_SPEC);

        seedApprovedCase(project, "Valid rejection", 400);
        seedApprovedCase(project, "Deliberately wrong expectation", 201);

        ExecutionSummary first = execute(project.getId());
        System.out.println("First run: " + first);
        assertEquals(2, first.total());
        assertEquals(1, first.passed());
        assertEquals(1, first.failed());
        assertEquals(0, first.invalid());
        assertEquals(0, first.error());

        ExecutionSummary second = execute(project.getId());
        System.out.println("Second run: " + second);
        assertEquals(first.total(), second.total());
        assertEquals(first.passed(), second.passed());
        assertEquals(first.failed(), second.failed());
        assertEquals(first.invalid(), second.invalid());
        assertEquals(first.error(), second.error());
        assertTrue(!first.runId().equals(second.runId()));

        List<ExecutionResultResponse> results = results(project.getId());
        assertEquals(4, results.size());
        assertEquals(4, testExecutionRepository.count());
        assertEquals(2, results.stream()
                .filter(result -> result.result() == ExecutionResult.PASSED)
                .count());
        assertEquals(2, results.stream()
                .filter(result -> result.result() == ExecutionResult.FAILED)
                .count());
    }

    private void seedApprovedCase(Project project, String name, int expectedStatus) {
        String definition = """
                {"testName":"%s","description":"Live execution test","method":"POST",
                 "endpoint":"/api/users","requestBody":{"name":"John","email":"invalid-email","age":25},
                 "expectedStatus":%d,"category":"NEGATIVE"}
                """.formatted(name, expectedStatus);
        testCaseRepository.save(new TestCase(
                project,
                name,
                "POST",
                "/api/users",
                TestCategory.NEGATIVE,
                TestOrigin.CLOUD_AI,
                ValidationStatus.VALID,
                null,
                ReviewStatus.APPROVED,
                definition,
                "v1",
                Instant.now()));
    }

    private ExecutionSummary execute(Long projectId) {
        ResponseEntity<ExecutionSummary> response = restTemplate.postForEntity(
                "/api/projects/" + projectId + "/execute", null, ExecutionSummary.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private List<ExecutionResultResponse> results(Long projectId) {
        ResponseEntity<List<ExecutionResultResponse>> response = restTemplate.exchange(
                "/api/projects/" + projectId + "/results",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                });
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody();
    }
}
