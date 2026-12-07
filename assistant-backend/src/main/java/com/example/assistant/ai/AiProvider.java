package com.example.assistant.ai;

public interface AiProvider {

    String generateTests(String prompt);

    /**
     * Generates tests and tags the generation with a prompt-template version.
     * Providers that do not persist generations may ignore the version.
     */
    default String generateTests(String prompt, String promptVersion) {
        return generateTests(prompt);
    }
}
