package com.example.assistant.evaluation;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.assistant.project.Project;
import com.example.assistant.project.ProjectNotFoundException;
import com.example.assistant.project.ProjectRepository;

@Service
@Transactional(readOnly = true)
public class EvaluationService {

    private final EvaluationReportRepository reportRepository;
    private final ProjectRepository projectRepository;

    public EvaluationService(EvaluationReportRepository reportRepository, ProjectRepository projectRepository) {
        this.reportRepository = reportRepository;
        this.projectRepository = projectRepository;
    }

    @Transactional
    public EvaluationReportResponse saveCoverage(Long projectId, CoverageReportRequest request) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        int lineTotal = request.lineCovered() + request.lineMissed();
        int branchTotal = request.branchCovered() + request.branchMissed();
        if (lineTotal == 0) {
            throw new InvalidCoverageReportException("Line coverage totals must be greater than zero");
        }

        double lineCoverage = percentage(request.lineCovered(), lineTotal);
        double branchCoverage = branchTotal == 0 ? 0.0 : percentage(request.branchCovered(), branchTotal);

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

    private static double percentage(int covered, int total) {
        return Math.round((100.0 * covered / total) * 100.0) / 100.0;
    }

    private EvaluationReportResponse toResponse(EvaluationReport report) {
        return new EvaluationReportResponse(
                report.getId(),
                report.getProject().getId(),
                report.getApproach(),
                report.getLineCovered(),
                report.getLineMissed(),
                report.getLineCoverage(),
                report.getBranchCovered(),
                report.getBranchMissed(),
                report.getBranchCoverage(),
                report.getCreatedAt());
    }
}
