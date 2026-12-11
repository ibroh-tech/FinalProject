package com.example.assistant.ai.gemini;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntUnaryOperator;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.client.RestClient;

import com.example.assistant.ai.AiProviderException;
import com.example.assistant.generation.GenerationStatus;
import com.example.assistant.generation.TestGeneration;
import com.example.assistant.generation.TestGenerationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

class GeminiAiProviderTest {

    private HttpServer server;
    private final AtomicInteger requestCount = new AtomicInteger();
    private final AtomicReference<String> lastApiKey = new AtomicReference<>();
    private final AtomicReference<String> lastRequestBody = new AtomicReference<>();
    private TestGenerationRepository generationRepository;

    @BeforeEach
    void setUp() {
        requestCount.set(0);
        lastApiKey.set(null);
        lastRequestBody.set(null);
        generationRepository = mock(TestGenerationRepository.class);
        when(generationRepository.save(any(TestGeneration.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void successfulCallReturnsTextAndRecordsGeneration() throws IOException {
        GeminiAiProvider provider = provider(call -> 200, "hello from gemini", 3, "test-key");

        String response = provider.generateTests("Generate tests for POST /api/users");

        assertEquals("hello from gemini", response);
        assertEquals(1, requestCount.get());
        assertEquals("test-key", lastApiKey.get());
        assertTrue(lastRequestBody.get().contains("Generate tests for POST /api/users"));
        assertTrue(lastRequestBody.get().contains("\"responseMimeType\":\"application/json\""));
        assertTrue(lastRequestBody.get().contains("\"responseJsonSchema\""));

        ArgumentCaptor<TestGeneration> captor = ArgumentCaptor.forClass(TestGeneration.class);
        verify(generationRepository, times(1)).save(captor.capture());
        TestGeneration generation = captor.getValue();
        assertEquals("GEMINI", generation.getProvider());
        assertEquals("test-model", generation.getModelName());
        assertEquals("v1", generation.getPromptVersion());
        assertEquals(GenerationStatus.SUCCESS, generation.getStatus());
        assertEquals("Generate tests for POST /api/users", generation.getPrompt());
        assertTrue(generation.getRequestBody().contains("Generate tests for POST /api/users"));
        assertTrue(generation.getRawResponse().contains("hello from gemini"));
        assertTrue(generation.getDurationMs() >= 0);
        assertNotNull(generation.getCreatedAt());
    }

    @Test
    void retriesRateLimitThenSucceeds() throws IOException {
        GeminiAiProvider provider = provider(call -> call == 1 ? 429 : 200, "recovered", 3, "test-key");

        String response = provider.generateTests("Retry me");

        assertEquals("recovered", response);
        assertEquals(2, requestCount.get());

        ArgumentCaptor<TestGeneration> captor = ArgumentCaptor.forClass(TestGeneration.class);
        verify(generationRepository, times(2)).save(captor.capture());
        List<GenerationStatus> statuses = captor.getAllValues().stream()
                .map(TestGeneration::getStatus)
                .toList();
        assertEquals(List.of(GenerationStatus.RATE_LIMITED, GenerationStatus.SUCCESS), statuses);
        assertTrue(captor.getAllValues().get(0).getRawResponse().contains("429"));
    }

    @Test
    void retriesTransientServerErrorThenSucceeds() throws IOException {
        GeminiAiProvider provider = provider(call -> call == 1 ? 503 : 200, "recovered from 503", 2, "test-key");

        String response = provider.generateTests("Retry on 503");

        assertEquals("recovered from 503", response);
        assertEquals(2, requestCount.get());

        ArgumentCaptor<TestGeneration> captor = ArgumentCaptor.forClass(TestGeneration.class);
        verify(generationRepository, times(2)).save(captor.capture());
        assertEquals(List.of(GenerationStatus.ERROR, GenerationStatus.SUCCESS),
                captor.getAllValues().stream().map(TestGeneration::getStatus).toList());
    }

    @Test
    void rateLimitExhaustionThrowsAndRecordsEveryAttempt() throws IOException {
        GeminiAiProvider provider = provider(call -> 429, "unused", 1, "test-key");

        AiProviderException exception = assertThrows(AiProviderException.class,
                () -> provider.generateTests("Always rate limited"));

        assertTrue(exception.getMessage().contains("rate limit"));
        assertEquals(2, requestCount.get());

        ArgumentCaptor<TestGeneration> captor = ArgumentCaptor.forClass(TestGeneration.class);
        verify(generationRepository, times(2)).save(captor.capture());
        assertTrue(captor.getAllValues().stream()
                .allMatch(generation -> generation.getStatus() == GenerationStatus.RATE_LIMITED));
    }

    @Test
    void missingApiKeyFailsWithoutCallingGemini() throws IOException {
        GeminiAiProvider provider = provider(call -> 200, "unused", 0, "");

        AiProviderException exception = assertThrows(AiProviderException.class,
                () -> provider.generateTests("No key"));

        assertTrue(exception.getMessage().contains("GEMINI_API_KEY"));
        assertEquals(0, requestCount.get());
        verifyNoInteractions(generationRepository);
    }

    @Test
    void malformedGeminiResponseRecordsError() throws IOException {
        GeminiAiProvider provider = provider(call -> 200, "", 0, "test-key", "{\"candidates\":[]}");

        AiProviderException exception = assertThrows(AiProviderException.class,
                () -> provider.generateTests("Bad response"));

        assertTrue(exception.getMessage().contains("did not contain text"));
        ArgumentCaptor<TestGeneration> captor = ArgumentCaptor.forClass(TestGeneration.class);
        verify(generationRepository).save(captor.capture());
        assertEquals(GenerationStatus.ERROR, captor.getValue().getStatus());
        assertFalse(captor.getValue().getRawResponse().isBlank());
    }

    private GeminiAiProvider provider(IntUnaryOperator statusPolicy, String successText,
                                      int maxRetries, String apiKey) throws IOException {
        return provider(statusPolicy, successText, maxRetries, apiKey, null);
    }

    private GeminiAiProvider provider(IntUnaryOperator statusPolicy, String successText,
                                      int maxRetries, String apiKey, String fixedResponse) throws IOException {
        startServer(statusPolicy, successText, fixedResponse);
        GeminiProperties properties = new GeminiProperties(
                "http://localhost:" + server.getAddress().getPort(),
                "test-model",
                apiKey,
                Duration.ofSeconds(2),
                maxRetries,
                Duration.ofMillis(5),
                Duration.ofMillis(10),
                Duration.ZERO);
        return new GeminiAiProvider(properties, new ObjectMapper(), generationRepository, RestClient.builder());
    }

    private void startServer(IntUnaryOperator statusPolicy, String successText, String fixedResponse)
            throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            requestCount.incrementAndGet();
            lastApiKey.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
            lastRequestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));

            int call = requestCount.get();
            int status = statusPolicy.applyAsInt(call);
            String body = fixedResponse != null
                    ? fixedResponse
                    : status == 200
                    ? "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\""
                    + successText + "\"}]}}]}"
                    : "{\"error\":{\"code\":" + status + ",\"message\":\"rate limited\"}}";

            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(bytes);
            }
        });
        server.start();
    }
}
