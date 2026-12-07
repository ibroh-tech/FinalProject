package com.example.assistant.generation;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.assistant.ai.AiProvider;
import com.example.assistant.analyzer.EndpointInfo;
import com.example.assistant.project.ProjectNotFoundException;
import com.example.assistant.project.ProjectRepository;
import com.example.assistant.testcase.TestCase;
import com.example.assistant.testcase.TestDefinition;

@Service
public class AiService {

    private final ProjectRepository projectRepository;
    private final AiProvider aiProvider;
    private final PromptTemplate promptTemplate;
    private final TestDefinitionParser testDefinitionParser;
    private final TestCaseWriter testCaseWriter;

    public AiService(ProjectRepository projectRepository, AiProvider aiProvider,
                     PromptTemplate promptTemplate, TestDefinitionParser testDefinitionParser,
                     TestCaseWriter testCaseWriter) {
        this.projectRepository = projectRepository;
        this.aiProvider = aiProvider;
        this.promptTemplate = promptTemplate;
        this.testDefinitionParser = testDefinitionParser;
        this.testCaseWriter = testCaseWriter;
    }

    public AiGenerationResult generateForEndpoint(Long projectId, EndpointInfo endpoint) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        String prompt = promptTemplate.render(endpoint);
        String response = aiProvider.generateTests(prompt, promptTemplate.version());
        List<TestDefinition> definitions = testDefinitionParser.parse(response);
        List<TestCase> saved = testCaseWriter.save(projectId, definitions, promptTemplate.version());

        return new AiGenerationResult(
                projectId,
                promptTemplate.version(),
                endpoint.method(),
                endpoint.path(),
                saved.size());
    }
}
