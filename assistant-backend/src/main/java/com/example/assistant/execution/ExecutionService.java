package com.example.assistant.execution;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.example.assistant.endpoint.ApiEndpoint;
import com.example.assistant.endpoint.ApiEndpointRepository;
import com.example.assistant.project.ProjectNotFoundException;
import com.example.assistant.project.ProjectRepository;
import com.example.assistant.testcase.ReviewStatus;
import com.example.assistant.testcase.TestCase;
import com.example.assistant.testcase.TestCaseRepository;
import com.example.assistant.testcase.TestDefinition;
import com.example.assistant.testcase.ValidationStatus;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.restassured.RestAssured;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

@Service
public class ExecutionService {

    private final ProjectRepository projectRepository;
    private final TestCaseRepository testCaseRepository;
    private final ApiEndpointRepository apiEndpointRepository;
    private final TestExecutionRepository testExecutionRepository;
    private final SampleApiDatabaseResetter sampleApiDatabaseResetter;
    private final SampleApiProperties properties;
    private final ObjectMapper objectMapper;

    public ExecutionService(ProjectRepository projectRepository, TestCaseRepository testCaseRepository,
                            ApiEndpointRepository apiEndpointRepository,
                            TestExecutionRepository testExecutionRepository,
                            SampleApiDatabaseResetter sampleApiDatabaseResetter,
                            SampleApiProperties properties, ObjectMapper objectMapper) {
        this.projectRepository = projectRepository;
        this.testCaseRepository = testCaseRepository;
        this.apiEndpointRepository = apiEndpointRepository;
        this.testExecutionRepository = testExecutionRepository;
        this.sampleApiDatabaseResetter = sampleApiDatabaseResetter;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public ExecutionSummary executeProject(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        List<TestCase> approved = testCaseRepository
                .findByProjectIdAndReviewStatusAndValidationStatusOrderByIdAsc(
                        projectId, ReviewStatus.APPROVED, ValidationStatus.VALID);
        if (approved.isEmpty()) {
            throw new NoApprovedTestsException(projectId);
        }

        sampleApiDatabaseResetter.reset();

        Set<String> allowedEndpoints = new HashSet<>();
        for (ApiEndpoint endpoint : apiEndpointRepository
                .findByProjectIdOrderByPathAscMethodAsc(projectId)) {
            allowedEndpoints.add(endpointKey(endpoint.getMethod(), endpoint.getPath()));
        }

        int maxRequests = Math.max(0, properties.maxRequests());
        List<TestCase> selected = approved.stream().limit(maxRequests).toList();
        int skipped = approved.size() - selected.size();
        String runId = UUID.randomUUID().toString();
        long runStart = System.nanoTime();

        int passed = 0;
        int failed = 0;
        int invalid = 0;
        int error = 0;

        for (TestCase testCase : selected) {
            ExecutionOutcome outcome = executeOne(runId, testCase, allowedEndpoints);
            switch (outcome.result()) {
                case PASSED -> passed++;
                case FAILED -> failed++;
                case INVALID -> invalid++;
                case ERROR -> error++;
            }
        }

        long durationMs = Duration.ofNanos(System.nanoTime() - runStart).toMillis();
        return new ExecutionSummary(projectId, runId, selected.size(), passed, failed, invalid, error,
                skipped, durationMs);
    }

    public List<ExecutionResultResponse> results(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));
        return testExecutionRepository.findAllForProject(projectId).stream()
                .map(this::toResponse)
                .toList();
    }

    private ExecutionOutcome executeOne(String runId, TestCase testCase, Set<String> allowedEndpoints) {
        TestDefinition definition;
        try {
            definition = objectMapper.readValue(testCase.getDefinitionJson(), TestDefinition.class);
        } catch (Exception exception) {
            return save(runId, testCase, 0, null, ExecutionResult.INVALID, 0,
                    "Stored definition is not valid JSON: " + rootMessage(exception));
        }

        String method = definition.method() == null
                ? ""
                : definition.method().toUpperCase(Locale.ROOT);
        String endpoint = definition.endpoint() == null ? "" : definition.endpoint();
        if (!allowedEndpoints.contains(endpointKey(method, endpoint))) {
            return save(runId, testCase, expectedStatus(definition), null, ExecutionResult.INVALID, 0,
                    "Endpoint " + method + " " + endpoint + " is not in the project's allowlist");
        }

        long start = System.nanoTime();
        try {
            Response response = request(method, endpoint, definition);
            long durationMs = Duration.ofNanos(System.nanoTime() - start).toMillis();
            int actualStatus = response.statusCode();
            ExecutionResult result = actualStatus == expectedStatus(definition)
                    ? ExecutionResult.PASSED
                    : ExecutionResult.FAILED;
            return save(runId, testCase, expectedStatus(definition), actualStatus, result, durationMs, null);
        } catch (Exception exception) {
            long durationMs = Duration.ofNanos(System.nanoTime() - start).toMillis();
            return save(runId, testCase, expectedStatus(definition), null, ExecutionResult.ERROR, durationMs,
                    rootMessage(exception));
        }
    }

    private Response request(String method, String endpoint, TestDefinition definition) throws Exception {
        long timeoutMs = Math.max(1, properties.requestTimeout().toMillis());
        RestAssuredConfig config = RestAssuredConfig.config()
                .httpClient(HttpClientConfig.httpClientConfig()
                        .setParam("http.connection.timeout", Math.toIntExact(timeoutMs))
                        .setParam("http.socket.timeout", Math.toIntExact(timeoutMs)));

        RequestSpecification request = RestAssured.given()
                .config(config)
                .baseUri(properties.baseUrl())
                .contentType(ContentType.JSON);

        String body = definition.requestBody() == null
                ? null
                : objectMapper.writeValueAsString(definition.requestBody());
        boolean hasBody = body != null && !body.isBlank() && !body.equals("{}");
        // Test definitions carry no path-parameter values; use 1 as the controlled sample ID.
        String executableEndpoint = endpoint.replaceAll("\\{[^}/]+}", "1");

        return switch (method) {
            case "GET" -> request.get(executableEndpoint);
            case "POST" -> {
                if (hasBody) {
                    request.body(body);
                }
                yield request.post(executableEndpoint);
            }
            case "PUT" -> {
                if (hasBody) {
                    request.body(body);
                }
                yield request.put(executableEndpoint);
            }
            case "PATCH" -> {
                if (hasBody) {
                    request.body(body);
                }
                yield request.patch(executableEndpoint);
            }
            case "DELETE" -> request.delete(executableEndpoint);
            default -> throw new IllegalArgumentException("Unsupported HTTP method: " + method);
        };
    }

    private ExecutionOutcome save(String runId, TestCase testCase, int expectedStatus, Integer actualStatus,
                                  ExecutionResult result, long durationMs, String errorMessage) {
        testExecutionRepository.save(new TestExecution(
                runId,
                testCase,
                expectedStatus,
                actualStatus,
                result,
                durationMs,
                errorMessage,
                Instant.now()));
        return new ExecutionOutcome(result);
    }

    private ExecutionResultResponse toResponse(TestExecution execution) {
        TestCase testCase = execution.getTestCase();
        return new ExecutionResultResponse(
                execution.getId(),
                execution.getRunId(),
                testCase.getId(),
                testCase.getTestName(),
                testCase.getMethod(),
                testCase.getEndpoint(),
                execution.getExpectedStatus(),
                execution.getActualStatus(),
                execution.getResult(),
                execution.getDurationMs(),
                execution.getErrorMessage(),
                execution.getExecutedAt());
    }

    private static int expectedStatus(TestDefinition definition) {
        return definition.expectedStatus() == null ? 0 : definition.expectedStatus();
    }

    private static String endpointKey(String method, String path) {
        return method.toUpperCase(Locale.ROOT) + " " + path;
    }

    private static String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null ? current.getClass().getSimpleName() : message;
    }

    private record ExecutionOutcome(ExecutionResult result) {
    }
}
