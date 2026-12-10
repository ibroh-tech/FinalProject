package com.example.assistant.evaluation;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CoverageReportRequest(
        @NotNull(message = "approach is required")
        EvaluationApproach approach,

        @Min(value = 0, message = "lineCovered must not be negative")
        int lineCovered,

        @Min(value = 0, message = "lineMissed must not be negative")
        int lineMissed,

        @Min(value = 0, message = "branchCovered must not be negative")
        int branchCovered,

        @Min(value = 0, message = "branchMissed must not be negative")
        int branchMissed
) {
}
