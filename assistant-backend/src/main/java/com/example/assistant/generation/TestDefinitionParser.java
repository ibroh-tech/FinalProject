package com.example.assistant.generation;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.assistant.testcase.TestDefinition;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class TestDefinitionParser {

    private static final TypeReference<List<TestDefinition>> DEFINITION_LIST = new TypeReference<>() {
    };

    private final ObjectMapper objectMapper;

    public TestDefinitionParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<TestDefinition> parse(String response) {
        if (response == null || response.isBlank()) {
            throw new AiResponseParseException("Gemini returned an empty test-definition response");
        }

        String cleaned = stripCodeFence(response.strip());
        try {
            List<TestDefinition> definitions = objectMapper.readValue(cleaned, DEFINITION_LIST);
            if (definitions == null) {
                throw new AiResponseParseException("Gemini returned JSON null instead of an array");
            }
            return definitions;
        } catch (JsonProcessingException exception) {
            throw new AiResponseParseException("Gemini response is not a valid test-definition JSON array",
                    exception);
        }
    }

    private static String stripCodeFence(String response) {
        if (!response.startsWith("```")) {
            return response;
        }
        int firstNewline = response.indexOf('\n');
        if (firstNewline < 0) {
            return response;
        }
        String withoutOpening = response.substring(firstNewline + 1);
        int closingFence = withoutOpening.lastIndexOf("```");
        return closingFence >= 0
                ? withoutOpening.substring(0, closingFence).strip()
                : withoutOpening.strip();
    }
}
