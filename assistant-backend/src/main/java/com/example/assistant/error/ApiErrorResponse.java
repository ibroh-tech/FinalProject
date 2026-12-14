package com.example.assistant.error;

import java.time.Instant;
import java.util.List;

/**
 * One error shape for every assistant API failure, so the dashboard can show a readable message
 * instead of Spring Boot's default error body (which omits {@code message} by default).
 */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<String> details
) {
}
