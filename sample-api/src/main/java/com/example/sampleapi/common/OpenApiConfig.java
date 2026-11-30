package com.example.sampleapi.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI sampleApiOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("AI Testing Assistant - Sample API")
                        .version("1.0.0")
                        .description("""
                                Sample REST API used as the system under test for the AI-powered
                                software testing assistant. It has exactly 15 endpoints covering
                                users, products, orders, and authentication. All errors share one
                                JSON body: timestamp, status, error, message, path, and details.
                                """)
                        .license(new License().name("Dissertation project - for evaluation use")))
                .addServersItem(new Server()
                        .url("http://localhost:8080")
                        .description("Local development server"))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("UUID")
                                .description("""
                                        Opaque access token returned by /api/auth/register,
                                        /api/auth/login, or /api/auth/refresh. The token is
                                        documented for future use; no endpoint requires it yet.
                                        """)));
    }
}
