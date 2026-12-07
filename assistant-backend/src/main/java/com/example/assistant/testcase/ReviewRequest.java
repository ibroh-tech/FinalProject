package com.example.assistant.testcase;

import jakarta.validation.constraints.NotNull;

public record ReviewRequest(
        @NotNull(message = "reviewStatus is required")
        ReviewStatus reviewStatus
) {
}
