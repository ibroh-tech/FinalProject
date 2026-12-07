package com.example.assistant.testcase;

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
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "test_cases", indexes = @Index(name = "idx_test_cases_project", columnList = "project_id"))
public class TestCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(length = 200)
    private String testName;

    @Column(length = 10)
    private String method;

    @Column(length = 1000)
    private String endpoint;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private TestCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TestOrigin origin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ValidationStatus validationStatus;

    @Column(columnDefinition = "TEXT")
    private String validationReason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReviewStatus reviewStatus;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String definitionJson;

    @Column(length = 20)
    private String promptVersion;

    @Column(nullable = false)
    private Instant createdAt;

    protected TestCase() {
    }

    public TestCase(Project project, String testName, String method, String endpoint, TestCategory category,
                    TestOrigin origin, ValidationStatus validationStatus, String validationReason,
                    ReviewStatus reviewStatus, String definitionJson, String promptVersion,
                    Instant createdAt) {
        this.project = project;
        this.testName = testName;
        this.method = method;
        this.endpoint = endpoint;
        this.category = category;
        this.origin = origin;
        this.validationStatus = validationStatus;
        this.validationReason = validationReason;
        this.reviewStatus = reviewStatus;
        this.definitionJson = definitionJson;
        this.promptVersion = promptVersion;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Project getProject() {
        return project;
    }

    public String getTestName() {
        return testName;
    }

    public String getMethod() {
        return method;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public TestCategory getCategory() {
        return category;
    }

    public TestOrigin getOrigin() {
        return origin;
    }

    public ValidationStatus getValidationStatus() {
        return validationStatus;
    }

    public String getValidationReason() {
        return validationReason;
    }

    public ReviewStatus getReviewStatus() {
        return reviewStatus;
    }

    public void review(ReviewStatus reviewStatus) {
        this.reviewStatus = reviewStatus;
    }

    public String getDefinitionJson() {
        return definitionJson;
    }

    public String getPromptVersion() {
        return promptVersion;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
