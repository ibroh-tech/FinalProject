package com.example.assistant.analyzer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;

import io.swagger.v3.core.util.Json;
import io.swagger.v3.core.util.Json31;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.parser.OpenAPIV3Parser;
import io.swagger.v3.parser.core.models.ParseOptions;
import io.swagger.v3.parser.core.models.SwaggerParseResult;

@Component
public class OpenApiAnalyzer {

    public List<EndpointInfo> analyze(String specification) {
        if (specification == null || specification.isBlank()) {
            throw new InvalidSpecificationException("OpenAPI specification is empty");
        }

        ParseOptions options = new ParseOptions();
        SwaggerParseResult result = new OpenAPIV3Parser().readContents(specification, null, options);
        OpenAPI openAPI = result.getOpenAPI();
        if (openAPI == null) {
            throw new InvalidSpecificationException(buildParseFailureMessage(result));
        }
        if (openAPI.getPaths() == null || openAPI.getPaths().isEmpty()) {
            throw new InvalidSpecificationException("OpenAPI specification contains no paths");
        }

        List<EndpointInfo> endpoints = new ArrayList<>();
        for (Map.Entry<String, PathItem> pathEntry : openAPI.getPaths().entrySet()) {
            String path = pathEntry.getKey();
            PathItem pathItem = pathEntry.getValue();
            for (Map.Entry<PathItem.HttpMethod, Operation> operationEntry
                    : pathItem.readOperationsMap().entrySet()) {
                Operation operation = operationEntry.getValue();
                RequestSchemaInfo request = extractRequestSchema(openAPI, operation);
                endpoints.add(new EndpointInfo(
                        operationEntry.getKey().name(),
                        path,
                        extractParameters(openAPI, pathItem, operation),
                        request.schema(),
                        request.requiredFields(),
                        extractResponseStatuses(operation)));
            }
        }

        if (endpoints.isEmpty()) {
            throw new InvalidSpecificationException("OpenAPI specification contains no operations");
        }
        endpoints.sort(Comparator.comparing(EndpointInfo::path).thenComparing(EndpointInfo::method));
        return endpoints;
    }

    private static List<EndpointParameter> extractParameters(OpenAPI openAPI, PathItem pathItem,
                                                             Operation operation) {
        Map<String, Parameter> merged = new LinkedHashMap<>();
        addParameters(openAPI, pathItem.getParameters(), merged);
        addParameters(openAPI, operation.getParameters(), merged);

        return merged.values().stream()
                .map(parameter -> new EndpointParameter(
                        parameter.getName(),
                        parameter.getIn(),
                        Boolean.TRUE.equals(parameter.getRequired()),
                        schemaType(openAPI, parameter.getSchema())))
                .toList();
    }

    private static void addParameters(OpenAPI openAPI, List<Parameter> parameters,
                                      Map<String, Parameter> target) {
        if (parameters == null) {
            return;
        }
        for (Parameter parameter : parameters) {
            Parameter resolved = resolveParameter(openAPI, parameter);
            if (resolved != null && resolved.getName() != null) {
                target.put(resolved.getIn() + ":" + resolved.getName(), resolved);
            }
        }
    }

    private static Parameter resolveParameter(OpenAPI openAPI, Parameter parameter) {
        Parameter current = parameter;
        Set<String> visited = new HashSet<>();
        while (current != null && current.get$ref() != null) {
            String ref = current.get$ref();
            if (!visited.add(ref) || openAPI.getComponents() == null
                    || openAPI.getComponents().getParameters() == null) {
                return null;
            }
            current = openAPI.getComponents().getParameters()
                    .get(ref.substring(ref.lastIndexOf('/') + 1));
        }
        return current;
    }

    private static String schemaType(OpenAPI openAPI, Schema<?> schema) {
        Schema<?> resolved = resolveSchema(openAPI, schema);
        if (resolved == null) {
            return null;
        }
        String type = resolved.getType();
        if (type == null && resolved.getTypes() != null && !resolved.getTypes().isEmpty()) {
            type = String.join("|", resolved.getTypes());
        }
        if (type == null) {
            type = "object";
        }
        return resolved.getFormat() == null ? type : type + " (" + resolved.getFormat() + ")";
    }

    private static RequestSchemaInfo extractRequestSchema(OpenAPI openAPI, Operation operation) {
        RequestBody requestBody = resolveRequestBody(openAPI, operation.getRequestBody());
        if (requestBody == null || requestBody.getContent() == null || requestBody.getContent().isEmpty()) {
            return new RequestSchemaInfo(null, List.of());
        }

        MediaType mediaType = requestBody.getContent().get("application/json");
        if (mediaType == null) {
            mediaType = requestBody.getContent().values().iterator().next();
        }
        if (mediaType == null || mediaType.getSchema() == null) {
            return new RequestSchemaInfo(null, List.of());
        }

        Schema<?> schema = resolveSchema(openAPI, mediaType.getSchema());
        if (schema == null) {
            return new RequestSchemaInfo(null, List.of());
        }

        JsonNode schemaJson;
        try {
            schemaJson = isOpenApi31(openAPI)
                    ? Json31.mapper().valueToTree(schema)
                    : Json.mapper().valueToTree(schema);
        } catch (IllegalArgumentException exception) {
            throw new InvalidSpecificationException("Could not serialise the request schema", exception);
        }
        List<String> requiredFields = schema.getRequired() == null
                ? List.of()
                : List.copyOf(schema.getRequired());
        return new RequestSchemaInfo(schemaJson, requiredFields);
    }

    private static boolean isOpenApi31(OpenAPI openAPI) {
        return openAPI.getOpenapi() != null && openAPI.getOpenapi().startsWith("3.1");
    }

    private static RequestBody resolveRequestBody(OpenAPI openAPI, RequestBody requestBody) {
        RequestBody current = requestBody;
        Set<String> visited = new HashSet<>();
        while (current != null && current.get$ref() != null) {
            String ref = current.get$ref();
            if (!visited.add(ref) || openAPI.getComponents() == null
                    || openAPI.getComponents().getRequestBodies() == null) {
                return null;
            }
            current = openAPI.getComponents().getRequestBodies()
                    .get(ref.substring(ref.lastIndexOf('/') + 1));
        }
        return current;
    }

    private static Schema<?> resolveSchema(OpenAPI openAPI, Schema<?> schema) {
        Schema<?> current = schema;
        Set<String> visited = new HashSet<>();
        while (current != null && current.get$ref() != null) {
            String ref = current.get$ref();
            if (!visited.add(ref) || openAPI.getComponents() == null
                    || openAPI.getComponents().getSchemas() == null) {
                return null;
            }
            current = openAPI.getComponents().getSchemas()
                    .get(ref.substring(ref.lastIndexOf('/') + 1));
        }
        return current;
    }

    private static List<Integer> extractResponseStatuses(Operation operation) {
        if (operation.getResponses() == null) {
            return List.of();
        }
        return operation.getResponses().keySet().stream()
                .map(OpenApiAnalyzer::parseStatus)
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
    }

    private static Integer parseStatus(String status) {
        try {
            return Integer.valueOf(status);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static String buildParseFailureMessage(SwaggerParseResult result) {
        if (result.getMessages() == null || result.getMessages().isEmpty()) {
            return "Could not parse OpenAPI specification";
        }
        return "Could not parse OpenAPI specification: " + String.join("; ", result.getMessages());
    }

    private record RequestSchemaInfo(JsonNode schema, List<String> requiredFields) {
    }
}
