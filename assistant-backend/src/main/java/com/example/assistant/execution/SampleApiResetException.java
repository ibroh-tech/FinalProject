package com.example.assistant.execution;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
public class SampleApiResetException extends RuntimeException {

    public SampleApiResetException(String message, Throwable cause) {
        super(message, cause);
    }
}
