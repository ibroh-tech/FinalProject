package com.example.assistant.execution;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class NoApprovedTestsException extends RuntimeException {

    public NoApprovedTestsException(Long projectId) {
        super("Project " + projectId + " has no approved valid tests to execute");
    }
}
