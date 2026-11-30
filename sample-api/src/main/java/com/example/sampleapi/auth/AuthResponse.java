package com.example.sampleapi.auth;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "AuthResponse", description = "Access and refresh tokens returned by authentication endpoints")
public record AuthResponse(
        @Schema(description = "Opaque access token", example = "3f2c1a9e-8b7d-4c6f-9a1e-5d4c3b2a1f0e")
        String accessToken,
        @Schema(description = "Opaque refresh token", example = "7d3f4a58-5d3e-4e4e-9d5e-2f1b6c7a8b9c")
        String refreshToken,
        @Schema(description = "Authorization scheme", example = "Bearer")
        String tokenType,
        @Schema(description = "Access token lifetime in seconds", example = "900")
        long expiresInSeconds
) {
}
