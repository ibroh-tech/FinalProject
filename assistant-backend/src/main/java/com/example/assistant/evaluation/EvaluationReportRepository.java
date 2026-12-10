package com.example.assistant.evaluation;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationReportRepository extends JpaRepository<EvaluationReport, Long> {

    List<EvaluationReport> findByProjectIdOrderByIdAsc(Long projectId);

    void deleteByProjectIdAndApproach(Long projectId, EvaluationApproach approach);
}
