package com.example.assistant.evaluation;

import java.time.Instant;

import com.example.assistant.project.Project;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "evaluation_reports")
public class EvaluationReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EvaluationApproach approach;

    @Column(nullable = false)
    private int lineCovered;

    @Column(nullable = false)
    private int lineMissed;

    @Column(nullable = false)
    private double lineCoverage;

    @Column(nullable = false)
    private int branchCovered;

    @Column(nullable = false)
    private int branchMissed;

    @Column(nullable = false)
    private double branchCoverage;

    /** PIT kills, when mutation testing was measured for this approach. */
    private Integer mutationKilled;

    /** PIT generated mutations; null when mutation testing was not measured. */
    private Integer mutationTotal;

    /** Percentage of killed mutants; null when mutation testing was not measured. */
    private Double mutationScore;

    /** Controlled defects detected by this suite; null when no defect run was recorded. */
    private Integer defectsDetected;

    /** Controlled defects applied to this suite; null when no defect run was recorded. */
    private Integer defectsTotal;

    @Column(nullable = false)
    private Instant createdAt;

    protected EvaluationReport() {
    }

    public EvaluationReport(Project project, EvaluationApproach approach, int lineCovered, int lineMissed,
                            double lineCoverage, int branchCovered, int branchMissed, double branchCoverage,
                            Integer mutationKilled, Integer mutationTotal, Double mutationScore,
                            Integer defectsDetected, Integer defectsTotal, Instant createdAt) {
        this.project = project;
        this.approach = approach;
        this.lineCovered = lineCovered;
        this.lineMissed = lineMissed;
        this.lineCoverage = lineCoverage;
        this.branchCovered = branchCovered;
        this.branchMissed = branchMissed;
        this.branchCoverage = branchCoverage;
        this.mutationKilled = mutationKilled;
        this.mutationTotal = mutationTotal;
        this.mutationScore = mutationScore;
        this.defectsDetected = defectsDetected;
        this.defectsTotal = defectsTotal;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Project getProject() {
        return project;
    }

    public EvaluationApproach getApproach() {
        return approach;
    }

    public int getLineCovered() {
        return lineCovered;
    }

    public int getLineMissed() {
        return lineMissed;
    }

    public double getLineCoverage() {
        return lineCoverage;
    }

    public int getBranchCovered() {
        return branchCovered;
    }

    public int getBranchMissed() {
        return branchMissed;
    }

    public double getBranchCoverage() {
        return branchCoverage;
    }

    public Integer getMutationKilled() {
        return mutationKilled;
    }

    public Integer getMutationTotal() {
        return mutationTotal;
    }

    public Double getMutationScore() {
        return mutationScore;
    }

    public Integer getDefectsDetected() {
        return defectsDetected;
    }

    public Integer getDefectsTotal() {
        return defectsTotal;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
