package com.example.assistant.project;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.assistant.testcase.TestCaseResponse;
import com.example.assistant.testcase.TestCaseService;

@RestController
@RequestMapping("/api/projects")
public class ProjectWorkflowController {

    private final ProjectGenerationService generationService;
    private final TestCaseService testCaseService;

    public ProjectWorkflowController(ProjectGenerationService generationService,
                                     TestCaseService testCaseService) {
        this.generationService = generationService;
        this.testCaseService = testCaseService;
    }

    @PostMapping("/{id}/generate")
    public GenerationSummary generate(@PathVariable Long id) {
        return generationService.generateForProject(id);
    }

    @GetMapping("/{id}/tests")
    public List<TestCaseResponse> tests(@PathVariable Long id) {
        return testCaseService.listForProject(id);
    }
}
