package com.example.sampleapi.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(name = "RegisterRequest", description = "Payload for creating an authentication account")
public record RegisterRequest(
        @Schema(description = "Account holder's name", example = "Test User", maxLength = 120)
        @NotBlank(message = "name must not be blank")
        @Size(max = 120, message = "name must be at most 120 characters")
        String name,

        @Schema(description = "Unique account email; stored in lowercase", example = "test@example.com",
                maxLength = 254)
        @NotBlank(message = "email must not be blank")
        @Email(message = "email must be a valid address")
        @Size(max = 254, message = "email must be at most 254 characters")
        String email,

        @Schema(description = "Password, 8-72 characters; stored as a BCrypt hash",
                example = "Password123!", minLength = 8, maxLength = 72, format = "password")
        @NotBlank(message = "password must not be blank")
        @Size(min = 8, max = 72, message = "password must be between 8 and 72 characters")
        String password
) {
}
