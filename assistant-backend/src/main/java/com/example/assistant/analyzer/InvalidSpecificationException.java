package com.example.assistant.analyzer;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidSpecificationException extends RuntimeException {

    public InvalidSpecificationException(String message) {
        super(message);
    }

    public InvalidSpecificationException(String message, Throwable cause) {
        super(message, cause);
    }
}
