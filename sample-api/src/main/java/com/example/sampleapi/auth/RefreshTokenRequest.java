package com.example.sampleapi.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(name = "RefreshTokenRequest", description = "Payload for rotating a token pair")
public record RefreshTokenRequest(
        @Schema(description = "Refresh token from register or login",
                example = "7d3f4a58-5d3e-4e4e-9d5e-2f1b6c7a8b9c")
        @NotBlank(message = "refreshToken must not be blank")
        String refreshToken
) {
}
