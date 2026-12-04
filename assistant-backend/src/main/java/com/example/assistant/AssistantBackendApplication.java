package com.example.assistant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AssistantBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(AssistantBackendApplication.class, args);
    }
}
