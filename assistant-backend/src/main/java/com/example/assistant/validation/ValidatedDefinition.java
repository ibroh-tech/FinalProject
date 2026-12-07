package com.example.assistant.validation;

import com.example.assistant.testcase.TestDefinition;
import com.example.assistant.testcase.ValidationStatus;

public record ValidatedDefinition(
        TestDefinition definition,
        ValidationStatus status,
        String reason
) {
}
