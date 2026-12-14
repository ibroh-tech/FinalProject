package com.example.assistant.evaluation;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.assistant.project.Project;
import com.example.assistant.project.ProjectNotFoundException;
import com.example.assistant.project.ProjectRepository;
import com.example.assistant.testcase.TestCaseRepository;
import com.example.assistant.testcase.TestOrigin;
import com.example.assistant.testcase.ValidationStatus;

@Service
@Transactional(readOnly = true)
public class EvaluationService {

    private final EvaluationReportRepository reportRepository;
    private final ProjectRepository projectRepository;
    private final TestCaseRepository testCaseRepository;

    public EvaluationService(EvaluationReportRepository reportRepository, ProjectRepository projectRepository,
                             TestCaseRepository testCaseRepository) {
        this.reportRepository = reportRepository;
        this.projectRepository = projectRepository;
        this.testCaseRepository = testCaseRepository;
    }

    @Transactional
    public EvaluationReportResponse saveCoverage(Long projectId, CoverageReportRequest request) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        int lineTotal = request.lineCovered() + request.lineMissed();
        int branchTotal = request.branchCovered() + request.branchMissed();
        if (lineTotal == 0) {
            throw new InvalidEvaluationReportException("Line coverage totals must be greater than zero");
        }

        double lineCoverage = percentage(request.lineCovered(), lineTotal);
        double branchCoverage = branchTotal == 0 ? 0.0 : percentage(request.branchCovered(), branchTotal);

        MutationCounts mutation = mutationCounts(request);
        DefectCounts defects = defectCounts(request);

        reportRepository.deleteByProjectIdAndApproach(projectId, request.approach());

        EvaluationReport report = new EvaluationReport(
                project,
                request.approach(),
                request.lineCovered(),
                request.lineMissed(),
                lineCoverage,
                request.branchCovered(),
                request.branchMissed(),
                branchCoverage,
                mutation.killed(),
                mutation.total(),
                mutation.score(),
                defects.detected(),
                defects.total(),
                Instant.now());
        return toResponse(reportRepository.save(report));
    }

    public List<EvaluationReportResponse> listForProject(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));
        return reportRepository.findByProjectIdOrderByIdAsc(projectId).stream()
                .map(this::toResponse)
                .toList();
    }

    private static MutationCounts mutationCounts(CoverageReportRequest request) {
        Integer killed = request.mutationKilled();
        Integer total = request.mutationTotal();
        if (killed == null && total == null) {
            return new MutationCounts(null, null, null);
        }
        if (killed == null || total == null) {
            throw new InvalidEvaluationReportException(
                    "mutationKilled and mutationTotal must be provided together");
        }
        if (total == 0) {
            throw new InvalidEvaluationReportException("mutationTotal must be greater than zero");
        }
        if (killed > total) {
            throw new InvalidEvaluationReportException("mutationKilled must not exceed mutationTotal");
        }
        return new MutationCounts(killed, total, percentage(killed, total));
    }

    private static DefectCounts defectCounts(CoverageReportRequest request) {
        Integer detected = request.defectsDetected();
        Integer total = request.defectsTotal();
        if (detected == null && total == null) {
            return new DefectCounts(null, null);
        }
        if (detected == null || total == null) {
            throw new InvalidEvaluationReportException(
                    "defectsDetected and defectsTotal must be provided together");
        }
        if (total == 0) {
            throw new InvalidEvaluationReportException("defectsTotal must be greater than zero");
        }
        if (detected > total) {
            throw new InvalidEvaluationReportException("defectsDetected must not exceed defectsTotal");
        }
        return new DefectCounts(detected, total);
    }

    private static double percentage(int covered, int total) {
        return Math.round((100.0 * covered / total) * 100.0) / 100.0;
    }

    private EvaluationReportResponse toResponse(EvaluationReport report) {
        Long projectId = report.getProject().getId();
        TestOrigin origin = originFor(report.getApproach());

        int generated = Math.toIntExact(testCaseRepository.countByProjectIdAndOrigin(projectId, origin));
        int valid = generated == 0
                ? 0
                : Math.toIntExact(testCaseRepository
                        .countByProjectIdAndOriginAndValidationStatus(projectId, origin,
                                ValidationStatus.VALID));

        return new EvaluationReportResponse(
                report.getId(),
                projectId,
                report.getApproach(),
                report.getLineCovered(),
                report.getLineMissed(),
                report.getLineCoverage(),
                report.getBranchCovered(),
                report.getBranchMissed(),
                report.getBranchCoverage(),
                report.getMutationKilled(),
                report.getMutationTotal(),
                report.getMutationScore(),
                report.getDefectsDetected(),
                report.getDefectsTotal(),
                generated == 0 ? null : generated,
                generated == 0 ? null : valid,
                generated == 0 ? null : percentage(valid, generated),
                report.getCreatedAt());
    }

    private static TestOrigin originFor(EvaluationApproach approach) {
        return switch (approach) {
            case MANUAL -> TestOrigin.MANUAL;
            case CLOUD_AI -> TestOrigin.CLOUD_AI;
            case LOCAL_AI -> TestOrigin.LOCAL_AI;
        };
    }

    private record MutationCounts(Integer killed, Integer total, Double score) {
    }

    private record DefectCounts(Integer detected, Integer total) {
    }
}
