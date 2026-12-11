package com.example.assistant.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.example.assistant.endpoint.ApiEndpoint;
import com.example.assistant.endpoint.ApiEndpointRepository;
import com.example.assistant.generation.TestGenerationRepository;
import com.example.assistant.project.Project;
import com.example.assistant.project.ProjectRepository;
import com.example.assistant.testcase.ReviewStatus;
import com.example.assistant.testcase.TestCase;
import com.example.assistant.testcase.TestCaseRepository;
import com.example.assistant.testcase.TestCategory;
import com.example.assistant.testcase.TestOrigin;
import com.example.assistant.testcase.ValidationStatus;
import com.sun.net.httpserver.HttpServer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ExecutionApiTest {

    private static final HttpServer STUB = startStub();

    @DynamicPropertySource
    static void executionProperties(DynamicPropertyRegistry registry) {
        registry.add("assistant.sample-api.base-url",
                () -> "http://localhost:" + STUB.getAddress().getPort());
        registry.add("assistant.sample-api.request-timeout", () -> "300ms");
        registry.add("assistant.sample-api.max-requests", () -> "100");
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ApiEndpointRepository apiEndpointRepository;

    @Autowired
    private TestCaseRepository testCaseRepository;

    @Autowired
    private TestExecutionRepository testExecutionRepository;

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

    @AfterAll
    static void stopStub() {
        STUB.stop(0);
        if (STUB.getExecutor() instanceof ExecutorService executor) {
            executor.shutdownNow();
        }
    }

    @Test
    void executesApprovedTestsAndProducesPassFailInvalidAndError() {
        Project project = projectRepository.save(
                new Project("Execution test", "REST Assured stub", Instant.now()));
        seedEndpoint(project, "GET", "/ok");
        seedEndpoint(project, "GET", "/slow");

        seedTestCase(project, "Pass", "GET", "/ok", 200, ReviewStatus.APPROVED);
        seedTestCase(project, "Deliberate wrong expectation", "GET", "/ok", 201, ReviewStatus.APPROVED);
        seedTestCase(project, "Times out", "GET", "/slow", 200, ReviewStatus.APPROVED);
        seedTestCase(project, "Not allowlisted", "GET", "/not-allowed", 200, ReviewStatus.APPROVED);
        seedTestCase(project, "Not approved", "GET", "/ok", 200, ReviewStatus.PENDING);

        ExecutionSummary first = execute(project.getId());

        assertEquals(4, first.total());
        assertEquals(1, first.passed());
        assertEquals(1, first.failed());
        assertEquals(1, first.invalid());
        assertEquals(1, first.error());
        assertEquals(0, first.skipped());
        assertEquals(4, testExecutionRepository.count());

        List<ExecutionResultResponse> results = results(project.getId());
        assertEquals(4, results.size());
        Set<ExecutionResult> resultTypes = results.stream()
                .map(ExecutionResultResponse::result)
                .collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of(ExecutionResult.PASSED, ExecutionResult.FAILED,
                ExecutionResult.INVALID, ExecutionResult.ERROR), resultTypes);
        assertTrue(results.stream()
                .filter(result -> result.result() == ExecutionResult.ERROR)
                .allMatch(result -> result.errorMessage() != null && !result.errorMessage().isBlank()));
        assertTrue(results.stream()
                .filter(result -> result.result() == ExecutionResult.FAILED)
                .allMatch(result -> result.actualStatus() != null && result.actualStatus() != result.expectedStatus()));

        ExecutionSummary second = execute(project.getId());

        assertEquals(first.total(), second.total());
        assertEquals(first.passed(), second.passed());
        assertEquals(first.failed(), second.failed());
        assertEquals(first.invalid(), second.invalid());
        assertEquals(first.error(), second.error());
        assertFalse(first.runId().equals(second.runId()));
        assertEquals(8, testExecutionRepository.count());
    }

    @Test
    void executesPathTemplateWithControlledSampleId() {
        Project project = projectRepository.save(
                new Project("Path template", "Execution test", Instant.now()));
        seedEndpoint(project, "GET", "/users/{id}");
        seedTestCase(project, "Path template", "GET", "/users/{id}", 200, ReviewStatus.APPROVED);

        ExecutionSummary summary = execute(project.getId());

        assertEquals(1, summary.total());
        assertEquals(1, summary.passed());
        assertEquals(0, summary.failed());
        assertEquals(0, summary.error());
    }

    @Test
    void noApprovedTestsReturns400() {
        Project project = projectRepository.save(
                new Project("No approved", "Execution test", Instant.now()));
        seedEndpoint(project, "GET", "/ok");
        seedTestCase(project, "Pending", "GET", "/ok", 200, ReviewStatus.PENDING);

        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/projects/" + project.getId() + "/execute", null, String.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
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
                org.springframework.http.HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                });
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private void seedEndpoint(Project project, String method, String path) {
        apiEndpointRepository.save(new ApiEndpoint(
                project, method, path, "[]", null, "[]", "[200]"));
    }

    private void seedTestCase(Project project, String name, String method, String endpoint,
                              int expectedStatus, ReviewStatus reviewStatus) {
        String definition = """
                {"testName":"%s","description":"Execution test","method":"%s","endpoint":"%s",
                 "requestBody":{},"expectedStatus":%d,"category":"POSITIVE"}
                """.formatted(name, method, endpoint, expectedStatus);
        testCaseRepository.save(new TestCase(
                project,
                name,
                method,
                endpoint,
                TestCategory.POSITIVE,
                TestOrigin.CLOUD_AI,
                ValidationStatus.VALID,
                null,
                reviewStatus,
                definition,
                "v1",
                Instant.now()));
    }

    private void cleanDatabase() {
        testExecutionRepository.deleteAll();
        testCaseRepository.deleteAll();
        testGenerationRepository.deleteAll();
        apiEndpointRepository.deleteAll();
        projectRepository.deleteAll();
    }

    private static HttpServer startStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/ok", exchange -> respond(exchange, 200));
            server.createContext("/users/1", exchange -> respond(exchange, 200));
            server.createContext("/slow", exchange -> {
                try {
                    Thread.sleep(1_500);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
                respond(exchange, 200);
            });
            server.setExecutor(Executors.newFixedThreadPool(4));
            server.start();
            return server;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int status) throws IOException {
        byte[] body = "stub".getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "text/plain");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(body);
        }
    }
}
