package com.example.assistant.generation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.example.assistant.analyzer.EndpointInfo;
import com.example.assistant.analyzer.OpenApiAnalyzer;
import com.example.assistant.endpoint.ApiEndpointRepository;
import com.example.assistant.project.Project;
import com.example.assistant.project.ProjectRepository;
import com.example.assistant.testcase.ReviewStatus;
import com.example.assistant.testcase.TestCase;
import com.example.assistant.testcase.TestCaseRepository;
import com.example.assistant.testcase.TestOrigin;
import com.example.assistant.testcase.ValidationStatus;

@SpringBootTest
@ActiveProfiles("mock-ai")
class AiServiceIntegrationTest {

    @Autowired
    private AiService aiService;

    @Autowired
    private OpenApiAnalyzer openApiAnalyzer;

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
    void generatesAndStoresTestCasesForOneEndpointWithMockProvider() throws IOException {
        Project project = projectRepository.save(
                new Project("Week 7 mock", "AI service integration", Instant.now()));
        EndpointInfo endpoint = findEndpoint("POST", "/api/users");

        AiGenerationResult result = aiService.generateForEndpoint(project.getId(), endpoint);

        assertEquals("v1", result.promptVersion());
        assertEquals("POST", result.method());
        assertEquals("/api/users", result.path());
        assertEquals(1, result.definitionCount());

        List<TestCase> cases = testCaseRepository.findAll();
        assertEquals(1, cases.size());
        TestCase testCase = cases.get(0);
        assertEquals("Reject invalid email", testCase.getTestName());
        assertEquals("POST", testCase.getMethod());
        assertEquals("/api/users", testCase.getEndpoint());
        assertEquals(TestOrigin.CLOUD_AI, testCase.getOrigin());
        assertEquals(ValidationStatus.PENDING, testCase.getValidationStatus());
        assertEquals(ReviewStatus.PENDING, testCase.getReviewStatus());
        assertEquals("v1", testCase.getPromptVersion());
        assertNotNull(testCase.getProject());
        assertTrue(testCase.getDefinitionJson().contains("invalid-email"));
    }

    private EndpointInfo findEndpoint(String method, String path) throws IOException {
        Path specPath = Path.of("..", "docs", "openapi.json").toAbsolutePath().normalize();
        String specification = Files.readString(specPath, StandardCharsets.UTF_8);
        return openApiAnalyzer.analyze(specification).stream()
                .filter(endpoint -> endpoint.method().equals(method) && endpoint.path().equals(path))
                .findFirst()
                .orElseThrow();
    }

    private void cleanDatabase() {
        testCaseRepository.deleteAll();
        testGenerationRepository.deleteAll();
        apiEndpointRepository.deleteAll();
        projectRepository.deleteAll();
    }
}
