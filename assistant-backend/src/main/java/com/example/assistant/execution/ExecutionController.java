package com.example.assistant.execution;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
public class ExecutionController {

    private final ExecutionService executionService;

    public ExecutionController(ExecutionService executionService) {
        this.executionService = executionService;
    }

    @PostMapping("/{id}/execute")
    public ExecutionSummary execute(@PathVariable Long id) {
        return executionService.executeProject(id);
    }

    @GetMapping("/{id}/results")
    public List<ExecutionResultResponse> results(@PathVariable Long id) {
        return executionService.results(id);
    }
}
