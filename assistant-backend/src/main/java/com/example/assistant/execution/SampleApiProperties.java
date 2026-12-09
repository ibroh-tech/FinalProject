package com.example.assistant.execution;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "assistant.sample-api")
public record SampleApiProperties(
        String baseUrl,
        String dbUrl,
        String dbUsername,
        String dbPassword,
        Duration requestTimeout,
        int maxRequests
) {

    @Override
    public String toString() {
        return "SampleApiProperties[baseUrl=" + baseUrl
                + ", dbUrl=" + dbUrl
                + ", dbUsername=" + dbUsername
                + ", dbPassword=***"
                + ", requestTimeout=" + requestTimeout
                + ", maxRequests=" + maxRequests
                + "]";
    }
}
