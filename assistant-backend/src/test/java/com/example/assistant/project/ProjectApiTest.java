package com.example.assistant.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.example.assistant.analyzer.EndpointInfo;
import com.example.assistant.endpoint.ApiEndpointRepository;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProjectApiTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ApiEndpointRepository apiEndpointRepository;

    @BeforeEach
    void setUp() {
        cleanDatabase();
    }

    @AfterEach
    void cleanUp() {
        cleanDatabase();
    }

    @Test
    void listsProjectsAndReturnsProjectDetail() {
        Long firstId = createProject("First project");
        createProject("Second project");

        ResponseEntity<List<ProjectResponse>> list = restTemplate.exchange(
                "/api/projects", HttpMethod.GET, null, new ParameterizedTypeReference<>() {
                });
        assertEquals(HttpStatus.OK, list.getStatusCode());
        assertNotNull(list.getBody());
        assertEquals(2, list.getBody().size());

        ResponseEntity<ProjectResponse> detail = restTemplate.getForEntity(
                "/api/projects/" + firstId, ProjectResponse.class);
        assertEquals(HttpStatus.OK, detail.getStatusCode());
        assertNotNull(detail.getBody());
        assertEquals("First project", detail.getBody().name());
    }

    @Test
    void allowsViteDevServerCorsPreflight() {
        HttpHeaders headers = new HttpHeaders();
        headers.setOrigin("http://localhost:5173");
        headers.setAccessControlRequestMethod(HttpMethod.POST);
        headers.setAccessControlRequestHeaders(List.of("content-type"));

        ResponseEntity<String> response = restTemplate.exchange(
                "/api/projects", HttpMethod.OPTIONS, new HttpEntity<>(headers), String.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("http://localhost:5173",
                response.getHeaders().getAccessControlAllowOrigin());
    }

    @Test
    void createUploadAndListEndpoints() throws IOException {
        Long projectId = createProject("Sample API");

        ResponseEntity<SpecificationUploadResponse> upload = restTemplate.postForEntity(
                "/api/projects/" + projectId + "/specification",
                new HttpEntity<>(sampleSpecification(), jsonHeaders()),
                SpecificationUploadResponse.class);

        assertEquals(HttpStatus.OK, upload.getStatusCode());
        assertNotNull(upload.getBody());
        assertEquals(15, upload.getBody().endpointCount());
        assertEquals(15, apiEndpointRepository.count());

        ResponseEntity<List<EndpointInfo>> response = restTemplate.exchange(
                "/api/projects/" + projectId + "/endpoints",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                });

        assertEquals(HttpStatus.OK, response.getStatusCode());
        List<EndpointInfo> endpoints = response.getBody();
        assertNotNull(endpoints);
        assertEquals(15, endpoints.size());

        EndpointInfo postUsers = endpoints.stream()
                .filter(endpoint -> endpoint.method().equals("POST") && endpoint.path().equals("/api/users"))
                .findFirst()
                .orElseThrow();
        assertEquals(Set.of("name", "email", "age"), Set.copyOf(postUsers.requiredFields()));
        assertEquals(Set.of(201, 400, 409), Set.copyOf(postUsers.responseStatuses()));
        assertNotNull(postUsers.requestSchema());
        assertTrue(postUsers.requestSchema().get("properties").has("email"));
    }

    @Test
    void reuploadingSpecificationReplacesExistingEndpoints() throws IOException {
        Long projectId = createProject("Replacement project");
        String specification = sampleSpecification();

        upload(projectId, specification);
        upload(projectId, specification);

        assertEquals(15, apiEndpointRepository.count());
        assertEquals(15, listEndpoints(projectId).size());
    }

    @Test
    void missingProjectReturns404() throws IOException {
        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/projects/999999/specification",
                new HttpEntity<>(sampleSpecification(), jsonHeaders()),
                String.class);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    }

    @Test
    void invalidSpecificationReturns400() {
        Long projectId = createProject("Invalid specification project");

        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/projects/" + projectId + "/specification",
                new HttpEntity<>("{not-valid-json", jsonHeaders()),
                String.class);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(0, apiEndpointRepository.count());
    }

    private Long createProject(String name) {
        ResponseEntity<ProjectResponse> response = restTemplate.postForEntity(
                "/api/projects",
                new HttpEntity<>(Map.of("name", name, "description", "Week 5 test project"), jsonHeaders()),
                ProjectResponse.class);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody().id();
    }

    private void upload(Long projectId, String specification) {
        ResponseEntity<SpecificationUploadResponse> response = restTemplate.postForEntity(
                "/api/projects/" + projectId + "/specification",
                new HttpEntity<>(specification, jsonHeaders()),
                SpecificationUploadResponse.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(15, response.getBody().endpointCount());
    }

    private List<EndpointInfo> listEndpoints(Long projectId) {
        ResponseEntity<List<EndpointInfo>> response = restTemplate.exchange(
                "/api/projects/" + projectId + "/endpoints",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                });

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        return response.getBody();
    }

    private static HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private static String sampleSpecification() throws IOException {
        Path path = Path.of("..", "docs", "openapi.json").toAbsolutePath().normalize();
        assertTrue(Files.exists(path), "Expected sample specification at " + path);
        return Files.readString(path, StandardCharsets.UTF_8);
    }

    private void cleanDatabase() {
        apiEndpointRepository.deleteAll();
        projectRepository.deleteAll();
    }
}
