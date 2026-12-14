package com.example.assistant.evaluation;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidEvaluationReportException extends RuntimeException {

    public InvalidEvaluationReportException(String message) {
        super(message);
    }
}
