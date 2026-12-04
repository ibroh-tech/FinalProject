package com.example.assistant.ai.gemini;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "assistant.ai.gemini")
public record GeminiProperties(
        String baseUrl,
        String model,
        String apiKey,
        Duration timeout,
        int maxRetries,
        Duration retryInitialDelay,
        Duration retryMaxDelay,
        Duration requestDelay
) {

    @Override
    public String toString() {
        return "GeminiProperties[baseUrl=" + baseUrl
                + ", model=" + model
                + ", apiKey=***"
                + ", timeout=" + timeout
                + ", maxRetries=" + maxRetries
                + ", retryInitialDelay=" + retryInitialDelay
                + ", retryMaxDelay=" + retryMaxDelay
                + ", requestDelay=" + requestDelay
                + "]";
    }
}
