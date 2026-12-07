package com.example.assistant.generation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.assistant.testcase.TestCategory;
import com.example.assistant.testcase.TestDefinition;
import com.fasterxml.jackson.databind.ObjectMapper;

class TestDefinitionParserTest {

    private final TestDefinitionParser parser = new TestDefinitionParser(new ObjectMapper());

    @Test
    void parsesValidDefinitionArray() {
        String response = """
                [
                  {
                    "testName": "Reject invalid email",
                    "description": "Email without @ must be rejected",
                    "method": "POST",
                    "endpoint": "/api/users",
                    "requestBody": {"name": "John", "email": "invalid-email", "age": 25},
                    "expectedStatus": 400,
                    "category": "NEGATIVE"
                  }
                ]
                """;

        List<TestDefinition> definitions = parser.parse(response);

        assertEquals(1, definitions.size());
        TestDefinition definition = definitions.get(0);
        assertEquals("Reject invalid email", definition.testName());
        assertEquals("POST", definition.method());
        assertEquals("/api/users", definition.endpoint());
        assertEquals(400, definition.expectedStatus());
        assertEquals(TestCategory.NEGATIVE, definition.category());
        assertEquals("invalid-email", definition.requestBody().get("email").asText());
    }

    @Test
    void acceptsJsonWrappedInMarkdownFence() {
        String response = """
                ```json
                [{"testName":"T","description":"D","method":"GET","endpoint":"/api/users/1",
                  "requestBody":{},"expectedStatus":200,"category":"POSITIVE"}]
                ```
                """;

        List<TestDefinition> definitions = parser.parse(response);

        assertEquals(1, definitions.size());
        assertNotNull(definitions.get(0).requestBody());
    }

    @Test
    void rejectsMalformedJson() {
        assertThrows(AiResponseParseException.class, () -> parser.parse("[{not-json"));
        assertThrows(AiResponseParseException.class, () -> parser.parse("  "));
    }
}
