package com.example.assistant.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

class MockAiProviderTest {

    @Test
    void returnsFixedTestDefinitionJson() throws Exception {
        String response = new MockAiProvider().generateTests("any prompt");

        JsonNode root = new ObjectMapper().readTree(response);
        assertTrue(root.isArray());
        assertEquals(1, root.size());
        assertEquals("Reject invalid email", root.get(0).get("testName").asText());
        assertEquals("POST", root.get(0).get("method").asText());
        assertEquals("/api/users", root.get(0).get("endpoint").asText());
        assertEquals(400, root.get(0).get("expectedStatus").asInt());
        assertEquals("NEGATIVE", root.get(0).get("category").asText());
    }
}
