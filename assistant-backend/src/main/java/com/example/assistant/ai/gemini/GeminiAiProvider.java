package com.example.assistant.ai.gemini;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.example.assistant.ai.AiProvider;
import com.example.assistant.ai.AiProviderException;
import com.example.assistant.generation.GenerationStatus;
import com.example.assistant.generation.TestGeneration;
import com.example.assistant.generation.TestGenerationRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

@Component
@Profile("!mock-ai")
public class GeminiAiProvider implements AiProvider {

    private static final Logger log = LoggerFactory.getLogger(GeminiAiProvider.class);
    private static final String PROVIDER = "GEMINI";
    private static final String DEFAULT_PROMPT_VERSION = "v1";
    private static final String MODEL_PATH = "/v1beta/models/{model}:generateContent";
    private static final String RESPONSE_SCHEMA_PATH = "prompts/v1/test-definitions-schema.json";

    private final GeminiProperties properties;
    private final ObjectMapper objectMapper;
    private final TestGenerationRepository generationRepository;
    private final RestClient restClient;
    private final JsonNode responseSchema;
    private final Object paceLock = new Object();

    private Instant lastRequestAt = Instant.EPOCH;

    public GeminiAiProvider(GeminiProperties properties, ObjectMapper objectMapper,
                            TestGenerationRepository generationRepository,
                            RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.generationRepository = generationRepository;
        this.responseSchema = loadResponseSchema();

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        int timeoutMs = Math.toIntExact(properties.timeout().toMillis());
        requestFactory.setConnectTimeout(timeoutMs);
        requestFactory.setReadTimeout(timeoutMs);

        this.restClient = restClientBuilder
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public String generateTests(String prompt) {
        return generateTests(prompt, DEFAULT_PROMPT_VERSION);
    }

    @Override
    public String generateTests(String prompt, String promptVersion) {
        if (prompt == null || prompt.isBlank()) {
            throw new AiProviderException("Prompt must not be blank");
        }
        if (properties.apiKey() == null || properties.apiKey().isBlank()) {
            throw new AiProviderException("GEMINI_API_KEY is not configured");
        }

        String requestBody = buildRequestBody(prompt);
        int attempts = Math.max(0, properties.maxRetries()) + 1;

        for (int attempt = 0; attempt < attempts; attempt++) {
            waitForRequestDelay();
            long attemptStart = System.nanoTime();

            try {
                String rawResponse = restClient.post()
                        .uri(MODEL_PATH, properties.model())
                        .header("x-goog-api-key", properties.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(String.class);

                String text;
                try {
                    text = extractText(rawResponse);
                } catch (AiProviderException exception) {
                    recordGeneration(prompt, promptVersion, requestBody, rawResponse, attemptStart,
                            GenerationStatus.ERROR);
                    throw exception;
                }

                recordGeneration(prompt, promptVersion, requestBody, rawResponse, attemptStart,
                        GenerationStatus.SUCCESS);
                return text;
            } catch (RestClientResponseException exception) {
                String rawResponse = exception.getResponseBodyAsString();
                int status = exception.getStatusCode().value();
                if (status == 429 || status >= 500) {
                    GenerationStatus recordedStatus = status == 429
                            ? GenerationStatus.RATE_LIMITED
                            : GenerationStatus.ERROR;
                    recordGeneration(prompt, promptVersion, requestBody, rawResponse, attemptStart,
                            recordedStatus);
                    if (attempt < attempts - 1) {
                        log.warn("Gemini transient status {} (attempt {}/{}); retrying",
                                status, attempt + 1, attempts);
                        sleep(backoff(attempt));
                        continue;
                    }
                    if (status == 429) {
                        throw new AiProviderException(
                                "Gemini rate limit exceeded after " + attempts + " attempt(s)", exception);
                    }
                    throw new AiProviderException(
                            "Gemini request failed after " + attempts + " attempt(s) with status "
                                    + status, exception);
                }

                recordGeneration(prompt, promptVersion, requestBody, rawResponse, attemptStart,
                        GenerationStatus.ERROR);
                throw new AiProviderException(
                        "Gemini request failed with status " + status, exception);
            } catch (RestClientException exception) {
                recordGeneration(prompt, promptVersion, requestBody, null, attemptStart,
                        GenerationStatus.ERROR);
                throw new AiProviderException("Gemini request failed", exception);
            }
        }

        throw new AiProviderException("Gemini request failed after " + attempts + " attempt(s)");
    }

    private String buildRequestBody(String prompt) {
        ObjectNode root = objectMapper.createObjectNode();
        root.putArray("contents")
                .addObject()
                .putArray("parts")
                .addObject()
                .put("text", prompt);

        ObjectNode generationConfig = root.putObject("generationConfig");
        generationConfig.put("responseMimeType", "application/json");
        generationConfig.set("responseJsonSchema", responseSchema);

        try {
            return objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException exception) {
            throw new AiProviderException("Could not build Gemini request", exception);
        }
    }

    private JsonNode loadResponseSchema() {
        try (InputStream input = new ClassPathResource(RESPONSE_SCHEMA_PATH).getInputStream()) {
            return objectMapper.readTree(input);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load " + RESPONSE_SCHEMA_PATH, exception);
        }
    }

    private String extractText(String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) {
            throw new AiProviderException("Gemini returned an empty response");
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(rawResponse);
        } catch (JsonProcessingException exception) {
            throw new AiProviderException("Gemini returned invalid JSON", exception);
        }

        JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
        if (!parts.isArray() || parts.isEmpty()) {
            throw new AiProviderException("Gemini response did not contain text");
        }

        StringBuilder text = new StringBuilder();
        for (JsonNode part : parts) {
            JsonNode value = part.get("text");
            if (value != null && value.isTextual()) {
                text.append(value.asText());
            }
        }
        if (text.isEmpty()) {
            throw new AiProviderException("Gemini response did not contain text");
        }
        return text.toString();
    }

    private void recordGeneration(String prompt, String promptVersion, String requestBody,
                                  String rawResponse, long attemptStart, GenerationStatus status) {
        long durationMs = Duration.ofNanos(System.nanoTime() - attemptStart).toMillis();
        generationRepository.save(new TestGeneration(
                PROVIDER,
                properties.model(),
                promptVersion,
                prompt,
                requestBody,
                rawResponse,
                durationMs,
                status,
                Instant.now()));
    }

    private void waitForRequestDelay() {
        Duration delay = properties.requestDelay();
        if (delay == null || delay.isZero() || delay.isNegative()) {
            return;
        }

        synchronized (paceLock) {
            Instant now = Instant.now();
            Instant nextAllowed = lastRequestAt.plus(delay);
            if (nextAllowed.isAfter(now)) {
                sleep(Duration.between(now, nextAllowed));
            }
            lastRequestAt = Instant.now();
        }
    }

    private Duration backoff(int attempt) {
        long base = properties.retryInitialDelay() == null
                ? 0
                : Math.max(0, properties.retryInitialDelay().toMillis());
        long max = properties.retryMaxDelay() == null
                ? base
                : Math.max(base, properties.retryMaxDelay().toMillis());
        long delay = base;
        for (int i = 0; i < attempt && delay < max; i++) {
            delay = Math.min(max, delay * 2);
        }
        return Duration.ofMillis(delay);
    }

    private static void sleep(Duration duration) {
        if (duration == null || duration.isZero() || duration.isNegative()) {
            return;
        }
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AiProviderException("Interrupted while waiting to call Gemini", exception);
        }
    }
}
