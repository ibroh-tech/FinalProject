package com.example.assistant.project;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.assistant.analyzer.EndpointInfo;
import com.example.assistant.generation.AiGenerationResult;
import com.example.assistant.generation.AiService;

@Service
public class ProjectGenerationService {

    private final ProjectRepository projectRepository;
    private final ProjectService projectService;
    private final AiService aiService;

    public ProjectGenerationService(ProjectRepository projectRepository, ProjectService projectService,
                                    AiService aiService) {
        this.projectRepository = projectRepository;
        this.projectService = projectService;
        this.aiService = aiService;
    }

    public GenerationSummary generateForProject(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        List<EndpointInfo> endpoints = projectService.listEndpoints(projectId);
        if (endpoints.isEmpty()) {
            throw new ProjectHasNoEndpointsException();
        }

        int generated = 0;
        int valid = 0;
        int invalid = 0;
        List<String> failures = new ArrayList<>();

        for (EndpointInfo endpoint : endpoints) {
            try {
                AiGenerationResult result = aiService.generateForEndpoint(projectId, endpoint);
                generated += result.definitionCount();
                valid += result.validCount();
                invalid += result.invalidCount();
            } catch (RuntimeException exception) {
                failures.add(endpoint.method() + " " + endpoint.path() + ": " + exception.getMessage());
            }
        }

        return new GenerationSummary(
                projectId,
                endpoints.size(),
                generated,
                valid,
                invalid,
                List.copyOf(failures));
    }
}
