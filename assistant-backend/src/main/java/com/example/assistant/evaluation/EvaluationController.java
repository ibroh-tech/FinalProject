package com.example.assistant.evaluation;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/projects")
public class EvaluationController {

    private final EvaluationService evaluationService;

    public EvaluationController(EvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    @PostMapping("/{id}/evaluation")
    public EvaluationReportResponse saveCoverage(@PathVariable Long id,
                                                 @Valid @RequestBody CoverageReportRequest request) {
        return evaluationService.saveCoverage(id, request);
    }

    @GetMapping("/{id}/evaluation")
    public List<EvaluationReportResponse> evaluation(@PathVariable Long id) {
        return evaluationService.listForProject(id);
    }
}
