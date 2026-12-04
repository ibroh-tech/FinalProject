package com.example.assistant.ai;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("mock-ai")
public class MockAiProvider implements AiProvider {

    private static final String FIXED_RESPONSE = """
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

    @Override
    public String generateTests(String prompt) {
        return FIXED_RESPONSE;
    }
}
