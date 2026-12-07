package com.example.assistant.testcase;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class TestNotApprovableException extends RuntimeException {

    public TestNotApprovableException(String message) {
        super(message);
    }
}
