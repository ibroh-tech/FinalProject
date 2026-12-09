package com.example.assistant.execution;

import java.time.Instant;

import com.example.assistant.testcase.TestCase;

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
@Table(name = "test_executions", indexes = @Index(name = "idx_test_executions_run", columnList = "run_id"))
public class TestExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 36)
    private String runId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_case_id", nullable = false)
    private TestCase testCase;

    @Column(nullable = false)
    private int expectedStatus;

    private Integer actualStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExecutionResult result;

    @Column(nullable = false)
    private long durationMs;

    @Column(columnDefinition = "TEXT")
    private String errorMessage;

    @Column(nullable = false)
    private Instant executedAt;

    protected TestExecution() {
    }

    public TestExecution(String runId, TestCase testCase, int expectedStatus, Integer actualStatus,
                         ExecutionResult result, long durationMs, String errorMessage, Instant executedAt) {
        this.runId = runId;
        this.testCase = testCase;
        this.expectedStatus = expectedStatus;
        this.actualStatus = actualStatus;
        this.result = result;
        this.durationMs = durationMs;
        this.errorMessage = errorMessage;
        this.executedAt = executedAt;
    }

    public Long getId() {
        return id;
    }

    public String getRunId() {
        return runId;
    }

    public TestCase getTestCase() {
        return testCase;
    }

    public int getExpectedStatus() {
        return expectedStatus;
    }

    public Integer getActualStatus() {
        return actualStatus;
    }

    public ExecutionResult getResult() {
        return result;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getExecutedAt() {
        return executedAt;
    }
}
