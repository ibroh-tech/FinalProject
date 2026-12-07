package com.example.assistant.generation;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.assistant.analyzer.EndpointInfo;
import com.example.assistant.analyzer.OpenApiAnalyzer;
import com.example.assistant.project.Project;
import com.example.assistant.project.ProjectRepository;
import com.example.assistant.project.ProjectService;
import com.example.assistant.testcase.TestCaseRepository;

/**
 * Manual live verification for Week 7. Generates structured test definitions for four
 * endpoints, one request per endpoint. Not part of the normal suite because the class name
 * does not match Surefire's "*Test" pattern.
 *
 * Run with GEMINI_API_KEY set:
 *   mvn -Dtest=StructuredGenerationManualCall test
 */
@SpringBootTest
@Tag("manual")
@EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY", matches = ".+")
class StructuredGenerationManualCall {

    private static final List<String> TARGETS = List.of(
            "POST /api/users",
            "POST /api/products",
            "POST /api/orders",
            "POST /api/auth/register");

    @Autowired
    private AiService aiService;

    @Autowired
    private OpenApiAnalyzer openApiAnalyzer;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private TestCaseRepository testCaseRepository;

    @Autowired
    private TestGenerationRepository testGenerationRepository;

    @Test
    void atLeastNinetyPercentOfEndpointResponsesParseAsValidJson() throws Exception {
        String specification = Files.readString(
                Path.of("..", "docs", "openapi.json").toAbsolutePath().normalize(),
                StandardCharsets.UTF_8);
        List<EndpointInfo> endpoints = openApiAnalyzer.analyze(specification);

        Project project = projectRepository.save(new Project(
                "Week 7 live " + Instant.now(),
                "Live structured-output verification",
                Instant.now()));
        projectService.uploadSpecification(project.getId(), specification);

        long casesBefore = testCaseRepository.count();
        Instant startedAt = Instant.now().minusSeconds(1);
        int parsedResponses = 0;
        int definitionsSaved = 0;

        for (String target : TARGETS) {
            EndpointInfo endpoint = endpoints.stream()
                    .filter(candidate -> (candidate.method() + " " + candidate.path()).equals(target))
                    .findFirst()
                    .orElseThrow();

            try {
                AiGenerationResult result = aiService.generateForEndpoint(project.getId(), endpoint);
                parsedResponses++;
                definitionsSaved += result.definitionCount();
                System.out.println("PARSED " + target + " -> " + result.definitionCount()
                        + " definitions (" + result.validCount() + " valid, "
                        + result.invalidCount() + " invalid)");
            } catch (AiResponseParseException exception) {
                System.out.println("PARSE FAILED " + target + ": " + exception.getMessage());
            }
        }

        double successRate = (double) parsedResponses / TARGETS.size();
        System.out.printf("Parse success: %d/%d (%.0f%%), definitions=%d%n",
                parsedResponses, TARGETS.size(), successRate * 100, definitionsSaved);

        assertTrue(successRate >= 0.90,
                "Expected at least 90% of endpoint responses to parse, got " + successRate);
        assertTrue(definitionsSaved > 0, "Expected at least one saved test definition");

        long casesAfter = testCaseRepository.count();
        assertTrue(casesAfter >= casesBefore + definitionsSaved);

        List<TestGeneration> latestGenerations = testGenerationRepository.findAll().stream()
                .filter(generation -> generation.getCreatedAt().isAfter(startedAt))
                .toList();
        assertTrue(latestGenerations.size() >= TARGETS.size());
        assertTrue(latestGenerations.stream()
                .allMatch(generation -> PromptTemplate.VERSION.equals(generation.getPromptVersion())));
    }
}
