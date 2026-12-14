package com.example.assistant.evaluation;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Coverage is required; mutation and defect metrics are optional because they are measured by
 * external tools (PIT and the controlled-defect runner) and are not available for every approach.
 */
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
        int branchMissed,

        @Min(value = 0, message = "mutationKilled must not be negative")
        Integer mutationKilled,

        @Min(value = 0, message = "mutationTotal must not be negative")
        Integer mutationTotal,

        @Min(value = 0, message = "defectsDetected must not be negative")
        Integer defectsDetected,

        @Min(value = 0, message = "defectsTotal must not be negative")
        Integer defectsTotal
) {
}
