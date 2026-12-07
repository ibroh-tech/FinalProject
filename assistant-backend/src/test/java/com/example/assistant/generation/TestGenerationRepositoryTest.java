package com.example.assistant.generation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class TestGenerationRepositoryTest {

    @Autowired
    private TestGenerationRepository generationRepository;

    @BeforeEach
    void setUp() {
        generationRepository.deleteAll();
    }

    @AfterEach
    void cleanUp() {
        generationRepository.deleteAll();
    }

    @Test
    void persistsPromptRequestBodyRawResponseAndStatus() {
        TestGeneration saved = generationRepository.save(new TestGeneration(
                "GEMINI",
                "test-model",
                "v1",
                "Generate tests for POST /api/users",
                "{\"contents\":[{\"parts\":[{\"text\":\"Generate tests for POST /api/users\"}]}]}",
                "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"[]\"}]}}]}",
                42,
                GenerationStatus.SUCCESS,
                Instant.now()));

        assertNotNull(saved.getId());
        TestGeneration loaded = generationRepository.findById(saved.getId()).orElseThrow();
        assertEquals("GEMINI", loaded.getProvider());
        assertEquals("test-model", loaded.getModelName());
        assertEquals("v1", loaded.getPromptVersion());
        assertTrue(loaded.getPrompt().contains("/api/users"));
        assertTrue(loaded.getRequestBody().contains("contents"));
        assertTrue(loaded.getRawResponse().contains("candidates"));
        assertEquals(42, loaded.getDurationMs());
        assertEquals(GenerationStatus.SUCCESS, loaded.getStatus());
        assertNotNull(loaded.getCreatedAt());
    }
}
