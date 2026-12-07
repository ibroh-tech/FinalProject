package com.example.assistant.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.assistant.endpoint.ApiEndpoint;
import com.example.assistant.endpoint.ApiEndpointRepository;
import com.example.assistant.project.Project;
import com.example.assistant.testcase.TestCase;
import com.example.assistant.testcase.TestCaseRepository;
import com.example.assistant.testcase.TestCategory;
import com.example.assistant.testcase.TestDefinition;
import com.example.assistant.testcase.ValidationStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

class TestCaseValidatorTest {

    private static final Long PROJECT_ID = 1L;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private ApiEndpointRepository apiEndpointRepository;
    private TestCaseRepository testCaseRepository;
    private TestCaseValidator validator;
    private TestDefinition validDefinition;

    @BeforeEach
    void setUp() throws Exception {
        Project project = new Project("Validation test", null, Instant.now());
        ApiEndpoint userEndpoint = new ApiEndpoint(
                project,
                "POST",
                "/api/users",
                "[]",
                null,
                "[]",
                "[201,400,409]");

        apiEndpointRepository = mock(ApiEndpointRepository.class);
        testCaseRepository = mock(TestCaseRepository.class);
        when(apiEndpointRepository.findByProjectIdOrderByPathAscMethodAsc(PROJECT_ID))
                .thenReturn(List.of(userEndpoint));
        when(testCaseRepository.findByProjectIdOrderByIdAsc(PROJECT_ID))
                .thenReturn(List.of());

        validator = new TestCaseValidator(apiEndpointRepository, testCaseRepository, objectMapper);
        validDefinition = definition(
                "Reject invalid email",
                "POST",
                "/api/users",
                objectMapper.readTree("{\"name\":\"John\",\"email\":\"invalid-email\",\"age\":25}"),
                400,
                TestCategory.NEGATIVE);
    }

    @Test
    void acceptsValidDefinition() {
        List<ValidatedDefinition> results = validator.validate(PROJECT_ID, List.of(validDefinition));

        assertEquals(1, results.size());
        assertEquals(ValidationStatus.VALID, results.get(0).status());
        assertNull(results.get(0).reason());
    }

    @Test
    void rejectsMissingTestName() {
        TestDefinition definition = definition(null, "POST", "/api/users",
                objectMapper.createObjectNode(), 400, TestCategory.NEGATIVE);

        List<ValidatedDefinition> results = validator.validate(PROJECT_ID, List.of(definition));

        assertEquals(ValidationStatus.INVALID, results.get(0).status());
        assertTrue(results.get(0).reason().contains("testName"));
    }

    @Test
    void rejectsMissingCategory() {
        TestDefinition definition = definition("Missing category", "POST", "/api/users",
                objectMapper.createObjectNode(), 400, null);

        List<ValidatedDefinition> results = validator.validate(PROJECT_ID, List.of(definition));

        assertEquals(ValidationStatus.INVALID, results.get(0).status());
        assertTrue(results.get(0).reason().contains("category"));
    }

    @Test
    void rejectsUnsupportedEndpoint() {
        TestDefinition definition = definition("Unsupported", "POST", "/api/unknown",
                objectMapper.createObjectNode(), 400, TestCategory.NEGATIVE);

        List<ValidatedDefinition> results = validator.validate(PROJECT_ID, List.of(definition));

        assertEquals(ValidationStatus.INVALID, results.get(0).status());
        assertTrue(results.get(0).reason().contains("not in the uploaded specification"));
    }

    @Test
    void rejectsUndocumentedStatus() {
        TestDefinition definition = definition("Wrong status", "POST", "/api/users",
                objectMapper.createObjectNode(), 500, TestCategory.NEGATIVE);

        List<ValidatedDefinition> results = validator.validate(PROJECT_ID, List.of(definition));

        assertEquals(ValidationStatus.INVALID, results.get(0).status());
        assertTrue(results.get(0).reason().contains("not documented"));
        assertTrue(results.get(0).reason().contains("201, 400, 409"));
    }

    @Test
    void rejectsOversizedBody() {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("padding", "x".repeat(20_000));
        TestDefinition definition = definition("Too large", "POST", "/api/users",
                body, 400, TestCategory.NEGATIVE);

        List<ValidatedDefinition> results = validator.validate(PROJECT_ID, List.of(definition));

        assertEquals(ValidationStatus.INVALID, results.get(0).status());
        assertTrue(results.get(0).reason().contains("byte limit"));
    }

    @Test
    void marksDuplicateWithinBatch() {
        List<ValidatedDefinition> results = validator.validate(PROJECT_ID,
                List.of(validDefinition, validDefinition));

        assertEquals(ValidationStatus.VALID, results.get(0).status());
        assertEquals(ValidationStatus.INVALID, results.get(1).status());
        assertTrue(results.get(1).reason().contains("Duplicate"));
    }

    @Test
    void marksDuplicateOfExistingValidTest() throws Exception {
        TestCase existing = mock(TestCase.class);
        when(existing.getValidationStatus()).thenReturn(ValidationStatus.VALID);
        when(existing.getDefinitionJson()).thenReturn(objectMapper.writeValueAsString(validDefinition));
        when(existing.getId()).thenReturn(7L);
        when(testCaseRepository.findByProjectIdOrderByIdAsc(PROJECT_ID))
                .thenReturn(List.of(existing));

        List<ValidatedDefinition> results = validator.validate(PROJECT_ID, List.of(validDefinition));

        assertEquals(ValidationStatus.INVALID, results.get(0).status());
        assertTrue(results.get(0).reason().contains("test case #7"));
    }

    private static TestDefinition definition(String testName, String method, String endpoint,
                                             JsonNode body, Integer expectedStatus, TestCategory category) {
        return new TestDefinition(testName, "Description", method, endpoint, body, expectedStatus, category);
    }
}
