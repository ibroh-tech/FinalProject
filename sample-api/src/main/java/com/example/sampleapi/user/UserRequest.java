package com.example.sampleapi.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(name = "UserRequest", description = "Payload for creating or replacing a user")
public record UserRequest(
        @Schema(description = "User's full name", example = "John Doe", maxLength = 120)
        @NotBlank(message = "name must not be blank")
        @Size(max = 120, message = "name must be at most 120 characters")
        String name,

        @Schema(description = "Unique email address; stored in lowercase", example = "john.doe@example.com",
                maxLength = 254)
        @NotBlank(message = "email must not be blank")
        @Email(message = "email must be a valid address")
        @Size(max = 254, message = "email must be at most 254 characters")
        String email,

        @Schema(description = "Age in years", example = "25", minimum = "1", maximum = "120")
        @NotNull(message = "age is required")
        @Min(value = 1, message = "age must be at least 1")
        @Max(value = 120, message = "age must be at most 120")
        Integer age
) {
}
