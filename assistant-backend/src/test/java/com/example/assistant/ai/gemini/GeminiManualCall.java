package com.example.assistant.ai.gemini;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.assistant.ai.AiProvider;
import com.example.assistant.generation.TestGenerationRepository;

/**
 * Manual smoke test that calls the real Gemini API. The class name deliberately does not match
 * Surefire's default "*Test" pattern, so it is not part of the normal suite. Run explicitly:
 *
 *   mvn -Dtest=GeminiManualCall test
 *
 * Requires GEMINI_API_KEY and a working model.
 */
@SpringBootTest
@Tag("manual")
@EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY", matches = ".+")
class GeminiManualCall {

    @Autowired
    private AiProvider aiProvider;

    @Autowired
    private TestGenerationRepository generationRepository;

    @Test
    void realGeminiCallReturnsTextAndStoresGeneration() {
        long before = generationRepository.count();

        String response = aiProvider.generateTests(
                "Reply with exactly the word GEMINI_OK and nothing else.");

        assertNotNull(response);
        assertFalse(response.isBlank());
        assertTrue(generationRepository.count() >= before + 1);
        System.out.println("Gemini response: " + response);
    }
}
