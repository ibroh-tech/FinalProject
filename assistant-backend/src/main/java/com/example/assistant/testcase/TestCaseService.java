package com.example.assistant.testcase;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.assistant.project.ProjectNotFoundException;
import com.example.assistant.project.ProjectRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
@Transactional(readOnly = true)
public class TestCaseService {

    private final TestCaseRepository testCaseRepository;
    private final ProjectRepository projectRepository;
    private final ObjectMapper objectMapper;

    public TestCaseService(TestCaseRepository testCaseRepository, ProjectRepository projectRepository,
                           ObjectMapper objectMapper) {
        this.testCaseRepository = testCaseRepository;
        this.projectRepository = projectRepository;
        this.objectMapper = objectMapper;
    }

    public List<TestCaseResponse> listForProject(Long projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));
        return testCaseRepository.findByProjectIdOrderByIdAsc(projectId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public TestCaseResponse review(Long testCaseId, ReviewRequest request) {
        TestCase testCase = testCaseRepository.findById(testCaseId)
                .orElseThrow(() -> new TestCaseNotFoundException(testCaseId));

        ReviewStatus status = request.reviewStatus();
        if (status == null || status == ReviewStatus.PENDING) {
            throw new InvalidReviewException("Review status must be APPROVED or REJECTED");
        }
        if (status == ReviewStatus.APPROVED && testCase.getValidationStatus() != ValidationStatus.VALID) {
            throw new TestNotApprovableException("Only VALID tests can be approved");
        }

        testCase.review(status);
        return toResponse(testCase);
    }

    private TestCaseResponse toResponse(TestCase testCase) {
        JsonNode definition = null;
        try {
            definition = objectMapper.readTree(testCase.getDefinitionJson());
        } catch (Exception exception) {
            // The stored definition should always be valid JSON; keep the response usable if not.
        }
        return new TestCaseResponse(
                testCase.getId(),
                testCase.getProject().getId(),
                testCase.getTestName(),
                testCase.getMethod(),
                testCase.getEndpoint(),
                testCase.getCategory(),
                testCase.getOrigin(),
                testCase.getValidationStatus(),
                testCase.getValidationReason(),
                testCase.getReviewStatus(),
                definition,
                testCase.getPromptVersion(),
                testCase.getCreatedAt());
    }
}
