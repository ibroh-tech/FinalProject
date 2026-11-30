package com.example.sampleapi.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(name = "LoginRequest", description = "Payload for logging in")
public record LoginRequest(
        @Schema(description = "Account email", example = "test@example.com")
        @NotBlank(message = "email must not be blank")
        String email,

        @Schema(description = "Account password", example = "Password123!", format = "password")
        @NotBlank(message = "password must not be blank")
        String password
) {
}
