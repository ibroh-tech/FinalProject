package com.example.assistant.project;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.assistant.analyzer.EndpointInfo;
import com.example.assistant.analyzer.EndpointParameter;
import com.example.assistant.analyzer.OpenApiAnalyzer;
import com.example.assistant.endpoint.ApiEndpoint;
import com.example.assistant.endpoint.ApiEndpointRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
@Transactional(readOnly = true)
public class ProjectService {

    private static final TypeReference<List<EndpointParameter>> PARAMETER_LIST =
            new TypeReference<>() {
            };
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };
    private static final TypeReference<List<Integer>> INTEGER_LIST = new TypeReference<>() {
    };

    private final ProjectRepository projectRepository;
    private final ApiEndpointRepository apiEndpointRepository;
    private final OpenApiAnalyzer openApiAnalyzer;
    private final ObjectMapper objectMapper;

    public ProjectService(ProjectRepository projectRepository,
                          ApiEndpointRepository apiEndpointRepository,
                          OpenApiAnalyzer openApiAnalyzer,
                          ObjectMapper objectMapper) {
        this.projectRepository = projectRepository;
        this.apiEndpointRepository = apiEndpointRepository;
        this.openApiAnalyzer = openApiAnalyzer;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ProjectResponse create(CreateProjectRequest request) {
        Project project = new Project(
                request.name().strip(),
                normalizeDescription(request.description()),
                Instant.now());
        return ProjectResponse.from(projectRepository.save(project));
    }

    public List<ProjectResponse> list() {
        return projectRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .map(ProjectResponse::from)
                .toList();
    }

    public ProjectResponse get(Long projectId) {
        return ProjectResponse.from(findProject(projectId));
    }

    @Transactional
    public SpecificationUploadResponse uploadSpecification(Long projectId, String specification) {
        Project project = findProject(projectId);
        List<EndpointInfo> endpoints = openApiAnalyzer.analyze(specification);

        apiEndpointRepository.deleteByProjectId(projectId);
        List<ApiEndpoint> entities = endpoints.stream()
                .map(endpoint -> toEntity(project, endpoint))
                .toList();
        apiEndpointRepository.saveAll(entities);
        return new SpecificationUploadResponse(projectId, entities.size());
    }

    public List<EndpointInfo> listEndpoints(Long projectId) {
        findProject(projectId);
        return apiEndpointRepository.findByProjectIdOrderByPathAscMethodAsc(projectId).stream()
                .map(this::toEndpointInfo)
                .toList();
    }

    private Project findProject(Long id) {
        return projectRepository.findById(id)
                .orElseThrow(() -> new ProjectNotFoundException(id));
    }

    private ApiEndpoint toEntity(Project project, EndpointInfo endpoint) {
        String requestSchemaJson = endpoint.requestSchema() == null
                ? null
                : writeJson(endpoint.requestSchema());
        return new ApiEndpoint(
                project,
                endpoint.method(),
                endpoint.path(),
                writeJson(endpoint.parameters()),
                requestSchemaJson,
                writeJson(endpoint.requiredFields()),
                writeJson(endpoint.responseStatuses()));
    }

    private EndpointInfo toEndpointInfo(ApiEndpoint endpoint) {
        JsonNode requestSchema = endpoint.getRequestSchemaJson() == null
                ? null
                : readJson(endpoint.getRequestSchemaJson(), JsonNode.class);
        return new EndpointInfo(
                endpoint.getMethod(),
                endpoint.getPath(),
                readJson(endpoint.getParametersJson(), PARAMETER_LIST),
                requestSchema,
                readJson(endpoint.getRequiredFieldsJson(), STRING_LIST),
                readJson(endpoint.getResponseStatusesJson(), INTEGER_LIST));
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialise endpoint data", exception);
        }
    }

    private <T> T readJson(String value, TypeReference<T> type) {
        try {
            return objectMapper.readValue(value, type);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not deserialise endpoint data", exception);
        }
    }

    private <T> T readJson(String value, Class<T> type) {
        try {
            return objectMapper.readValue(value, type);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not deserialise endpoint data", exception);
        }
    }

    private static String normalizeDescription(String description) {
        if (description == null) {
            return null;
        }
        String trimmed = description.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
