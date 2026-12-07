package com.example.assistant.generation;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.assistant.project.Project;
import com.example.assistant.project.ProjectRepository;
import com.example.assistant.testcase.ReviewStatus;
import com.example.assistant.testcase.TestCase;
import com.example.assistant.testcase.TestCaseRepository;
import com.example.assistant.testcase.TestDefinition;
import com.example.assistant.testcase.TestOrigin;
import com.example.assistant.validation.ValidatedDefinition;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class TestCaseWriter {

    private final ProjectRepository projectRepository;
    private final TestCaseRepository testCaseRepository;
    private final ObjectMapper objectMapper;

    public TestCaseWriter(ProjectRepository projectRepository, TestCaseRepository testCaseRepository,
                          ObjectMapper objectMapper) {
        this.projectRepository = projectRepository;
        this.testCaseRepository = testCaseRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public List<TestCase> save(Long projectId, List<ValidatedDefinition> validatedDefinitions,
                               String promptVersion) {
        Project project = projectRepository.getReferenceById(projectId);
        Instant now = Instant.now();

        List<TestCase> cases = validatedDefinitions.stream()
                .map(validated -> {
                    TestDefinition definition = validated.definition();
                    return new TestCase(
                            project,
                            definition.testName(),
                            definition.method(),
                            definition.endpoint(),
                            definition.category(),
                            TestOrigin.CLOUD_AI,
                            validated.status(),
                            validated.reason(),
                            ReviewStatus.PENDING,
                            writeDefinition(definition),
                            promptVersion,
                            now);
                })
                .toList();

        return testCaseRepository.saveAll(cases);
    }

    private String writeDefinition(TestDefinition definition) {
        try {
            return objectMapper.writeValueAsString(definition);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialise a generated test definition", exception);
        }
    }
}
