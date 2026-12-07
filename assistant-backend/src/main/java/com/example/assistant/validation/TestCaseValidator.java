package com.example.assistant.validation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.stereotype.Component;

import com.example.assistant.endpoint.ApiEndpoint;
import com.example.assistant.endpoint.ApiEndpointRepository;
import com.example.assistant.testcase.TestCase;
import com.example.assistant.testcase.TestCaseRepository;
import com.example.assistant.testcase.TestDefinition;
import com.example.assistant.testcase.ValidationStatus;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class TestCaseValidator {

    private static final int MAX_BODY_BYTES = 16_384;

    private final ApiEndpointRepository apiEndpointRepository;
    private final TestCaseRepository testCaseRepository;
    private final ObjectMapper objectMapper;

    public TestCaseValidator(ApiEndpointRepository apiEndpointRepository,
                             TestCaseRepository testCaseRepository,
                             ObjectMapper objectMapper) {
        this.apiEndpointRepository = apiEndpointRepository;
        this.testCaseRepository = testCaseRepository;
        this.objectMapper = objectMapper;
    }

    public List<ValidatedDefinition> validate(Long projectId, List<TestDefinition> definitions) {
        Map<String, Set<Integer>> documentedStatuses = loadDocumentedStatuses(projectId);
        Map<DuplicateKey, String> seen = loadExistingValidTests(projectId);

        List<ValidatedDefinition> results = new ArrayList<>();
        for (TestDefinition definition : definitions) {
            String structuralError = structuralError(definition);
            if (structuralError != null) {
                results.add(invalid(definition, structuralError));
                continue;
            }

            String method = definition.method().toUpperCase(Locale.ROOT);
            String endpoint = definition.endpoint();
            Set<Integer> statuses = documentedStatuses.get(endpointKey(method, endpoint));
            if (statuses == null) {
                results.add(invalid(definition,
                        "Endpoint " + method + " " + endpoint + " is not in the uploaded specification"));
                continue;
            }
            if (!statuses.contains(definition.expectedStatus())) {
                String documented = statuses.isEmpty() ? "none" : statuses.toString()
                        .replace("[", "").replace("]", "");
                results.add(invalid(definition,
                        "Expected status " + definition.expectedStatus() + " is not documented for "
                                + method + " " + endpoint + " (documented: " + documented + ")"));
                continue;
            }

            if (bodySize(definition) > MAX_BODY_BYTES) {
                results.add(invalid(definition,
                        "Request body is larger than the " + MAX_BODY_BYTES + "-byte limit"));
                continue;
            }

            DuplicateKey duplicateKey = duplicateKey(method, endpoint,
                    definition.expectedStatus(), definition.requestBody());
            String duplicateOf = seen.get(duplicateKey);
            if (duplicateOf != null) {
                results.add(invalid(definition,
                        "Duplicate of " + duplicateOf
                                + " (same method, endpoint, body and expected status)"));
                continue;
            }

            seen.put(duplicateKey, "a test case in this generation");
            results.add(new ValidatedDefinition(definition, ValidationStatus.VALID, null));
        }
        return results;
    }

    private Map<String, Set<Integer>> loadDocumentedStatuses(Long projectId) {
        Map<String, Set<Integer>> result = new HashMap<>();
        for (ApiEndpoint endpoint : apiEndpointRepository
                .findByProjectIdOrderByPathAscMethodAsc(projectId)) {
            result.put(endpointKey(endpoint.getMethod().toUpperCase(Locale.ROOT), endpoint.getPath()),
                    parseStatuses(endpoint.getResponseStatusesJson()));
        }
        return result;
    }

    private Map<DuplicateKey, String> loadExistingValidTests(Long projectId) {
        Map<DuplicateKey, String> seen = new HashMap<>();
        for (TestCase testCase : testCaseRepository.findByProjectIdOrderByIdAsc(projectId)) {
            if (testCase.getValidationStatus() != ValidationStatus.VALID) {
                continue;
            }
            DuplicateKey key = duplicateKeyFromDefinitionJson(testCase.getDefinitionJson());
            if (key != null) {
                seen.putIfAbsent(key, "test case #" + testCase.getId());
            }
        }
        return seen;
    }

    private DuplicateKey duplicateKeyFromDefinitionJson(String definitionJson) {
        try {
            JsonNode node = objectMapper.readTree(definitionJson);
            String method = text(node, "method");
            String endpoint = text(node, "endpoint");
            JsonNode statusNode = node.get("expectedStatus");
            JsonNode body = node.get("requestBody");
            if (method == null || endpoint == null || statusNode == null || !statusNode.canConvertToInt()
                    || body == null) {
                return null;
            }
            return duplicateKey(method.toUpperCase(Locale.ROOT), endpoint, statusNode.asInt(), body);
        } catch (Exception exception) {
            return null;
        }
    }

    private Set<Integer> parseStatuses(String json) {
        try {
            List<Integer> statuses = objectMapper.readValue(json, new TypeReference<>() {
            });
            return new TreeSet<>(statuses);
        } catch (Exception exception) {
            return Set.of();
        }
    }

    private String structuralError(TestDefinition definition) {
        if (definition.testName() == null || definition.testName().isBlank()) {
            return "testName is required";
        }
        if (definition.testName().length() > 200) {
            return "testName must be at most 200 characters";
        }
        if (definition.description() == null || definition.description().isBlank()) {
            return "description is required";
        }
        if (definition.method() == null || definition.method().isBlank()) {
            return "method is required";
        }
        if (definition.endpoint() == null || !definition.endpoint().startsWith("/")) {
            return "endpoint is required and must start with '/'";
        }
        if (definition.requestBody() == null || !definition.requestBody().isObject()) {
            return "requestBody must be a JSON object (use {} when there is no body)";
        }
        if (definition.expectedStatus() == null) {
            return "expectedStatus is required";
        }
        if (definition.category() == null) {
            return "category must be POSITIVE, NEGATIVE or BOUNDARY";
        }
        return null;
    }

    private long bodySize(TestDefinition definition) {
        try {
            return objectMapper.writeValueAsBytes(definition.requestBody()).length;
        } catch (Exception exception) {
            return Long.MAX_VALUE;
        }
    }

    private static String endpointKey(String method, String path) {
        return method + " " + path;
    }

    private static DuplicateKey duplicateKey(String method, String endpoint, int expectedStatus,
                                             JsonNode requestBody) {
        return new DuplicateKey(method, endpoint, expectedStatus, canonicalJson(requestBody));
    }

    private static String canonicalJson(JsonNode node) {
        if (node == null || node.isNull()) {
            return "null";
        }
        if (node.isObject()) {
            List<String> names = new ArrayList<>();
            node.fieldNames().forEachRemaining(names::add);
            Collections.sort(names);
            StringBuilder result = new StringBuilder("{");
            for (int i = 0; i < names.size(); i++) {
                if (i > 0) {
                    result.append(',');
                }
                result.append('"').append(escape(names.get(i))).append("\":")
                        .append(canonicalJson(node.get(names.get(i))));
            }
            return result.append('}').toString();
        }
        if (node.isArray()) {
            StringBuilder result = new StringBuilder("[");
            for (int i = 0; i < node.size(); i++) {
                if (i > 0) {
                    result.append(',');
                }
                result.append(canonicalJson(node.get(i)));
            }
            return result.append(']').toString();
        }
        return node.toString();
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && value.isTextual() ? value.asText() : null;
    }

    private static ValidatedDefinition invalid(TestDefinition definition, String reason) {
        return new ValidatedDefinition(definition, ValidationStatus.INVALID, reason);
    }

    private record DuplicateKey(String method, String endpoint, int expectedStatus, String body) {
    }
}
