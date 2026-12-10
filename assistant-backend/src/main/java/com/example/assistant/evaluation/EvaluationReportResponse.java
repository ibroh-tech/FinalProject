package com.example.assistant.evaluation;

import java.time.Instant;

public record EvaluationReportResponse(
        Long id,
        Long projectId,
        EvaluationApproach approach,
        int lineCovered,
        int lineMissed,
        double lineCoverage,
        int branchCovered,
        int branchMissed,
        double branchCoverage,
        Instant createdAt
) {
}
