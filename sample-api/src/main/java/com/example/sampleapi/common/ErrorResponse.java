package com.example.sampleapi.common;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ErrorResponse", description = "Consistent error body used by every endpoint")
public record ErrorResponse(
        @Schema(description = "Time the error was produced (UTC)", example = "2026-11-30T06:15:30.123Z")
        Instant timestamp,
        @Schema(description = "HTTP status code", example = "409")
        int status,
        @Schema(description = "HTTP reason phrase", example = "Conflict")
        String error,
        @Schema(description = "Human-readable explanation", example = "A shipped order cannot be cancelled")
        String message,
        @Schema(description = "Request path", example = "/api/orders/1/cancel")
        String path,
        @Schema(description = "Field-level validation details; empty for non-validation errors",
                example = "[\"quantity: quantity must be at least 1\"]")
        List<String> details
) {

    public static ErrorResponse of(HttpStatus status, String message, String path, List<String> details) {
        return new ErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                path,
                details == null ? List.of() : List.copyOf(details));
    }
}
