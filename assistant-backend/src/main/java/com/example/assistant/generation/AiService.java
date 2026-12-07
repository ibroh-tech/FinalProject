package com.example.assistant.generation;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.assistant.ai.AiProvider;
import com.example.assistant.analyzer.EndpointInfo;
import com.example.assistant.project.ProjectNotFoundException;
import com.example.assistant.project.ProjectRepository;
import com.example.assistant.testcase.TestCase;
import com.example.assistant.testcase.TestDefinition;
import com.example.assistant.testcase.ValidationStatus;
import com.example.assistant.validation.TestCaseValidator;
import com.example.assistant.validation.ValidatedDefinition;

@Service
public class AiService {

    private final ProjectRepository projectRepository;
    private final AiProvider aiProvider;
    private final PromptTemplate promptTemplate;
    private final TestDefinitionParser testDefinitionParser;
    private final TestCaseValidator testCaseValidator;
    private final TestCaseWriter testCaseWriter;

    public AiService(ProjectRepository projectRepository, AiProvider aiProvider,
                     PromptTemplate promptTemplate, TestDefinitionParser testDefinitionParser,
                     TestCaseValidator testCaseValidator, TestCaseWriter testCaseWriter) {
        this.projectRepository = projectRepository;
        this.aiProvider = aiProvider;
        this.promptTemplate = promptTemplate;
        this.testDefinitionParser = testDefinitionParser;
        this.testCaseValidator = testCaseValidator;
        this.testCaseWriter = testCaseWriter;
    }

    public AiGenerationResult generateForEndpoint(Long projectId, EndpointInfo endpoint) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        String prompt = promptTemplate.render(endpoint);
        String response = aiProvider.generateTests(prompt, promptTemplate.version());
        List<TestDefinition> definitions = testDefinitionParser.parse(response);
        List<ValidatedDefinition> validated = testCaseValidator.validate(projectId, definitions);
        List<TestCase> saved = testCaseWriter.save(projectId, validated, promptTemplate.version());

        int validCount = (int) validated.stream()
                .filter(item -> item.status() == ValidationStatus.VALID)
                .count();
        int invalidCount = validated.size() - validCount;

        return new AiGenerationResult(
                projectId,
                promptTemplate.version(),
                endpoint.method(),
                endpoint.path(),
                saved.size(),
                validCount,
                invalidCount);
    }
}
