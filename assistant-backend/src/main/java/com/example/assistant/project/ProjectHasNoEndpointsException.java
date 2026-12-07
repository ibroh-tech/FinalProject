package com.example.assistant.project;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class ProjectHasNoEndpointsException extends RuntimeException {

    public ProjectHasNoEndpointsException() {
        super("Project has no endpoints; upload an OpenAPI specification first");
    }
}
