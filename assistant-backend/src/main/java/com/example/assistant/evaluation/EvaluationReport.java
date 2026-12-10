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

    @Column(nullable = false)
    private Instant createdAt;

    protected EvaluationReport() {
    }

    public EvaluationReport(Project project, EvaluationApproach approach, int lineCovered, int lineMissed,
                            double lineCoverage, int branchCovered, int branchMissed, double branchCoverage,
                            Instant createdAt) {
        this.project = project;
        this.approach = approach;
        this.lineCovered = lineCovered;
        this.lineMissed = lineMissed;
        this.lineCoverage = lineCoverage;
        this.branchCovered = branchCovered;
        this.branchMissed = branchMissed;
        this.branchCoverage = branchCoverage;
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

    public Instant getCreatedAt() {
        return createdAt;
    }
}
