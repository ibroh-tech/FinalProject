package com.example.assistant.generation;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "test_generations")
public class TestGeneration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String provider;

    @Column(nullable = false, length = 100)
    private String modelName;

    @Column(length = 20)
    private String promptVersion;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String prompt;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String requestBody;

    @Column(columnDefinition = "TEXT")
    private String rawResponse;

    @Column(nullable = false)
    private long durationMs;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GenerationStatus status;

    @Column(nullable = false)
    private Instant createdAt;

    protected TestGeneration() {
    }

    public TestGeneration(String provider, String modelName, String promptVersion, String prompt,
                          String requestBody, String rawResponse, long durationMs,
                          GenerationStatus status, Instant createdAt) {
        this.provider = provider;
        this.modelName = modelName;
        this.promptVersion = promptVersion;
        this.prompt = prompt;
        this.requestBody = requestBody;
        this.rawResponse = rawResponse;
        this.durationMs = durationMs;
        this.status = status;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getProvider() {
        return provider;
    }

    public String getModelName() {
        return modelName;
    }

    public String getPromptVersion() {
        return promptVersion;
    }

    public String getPrompt() {
        return prompt;
    }

    public String getRequestBody() {
        return requestBody;
    }

    public String getRawResponse() {
        return rawResponse;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public GenerationStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
