package com.example.sampleapi.user;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "UserResponse", description = "User returned by the API")
public record UserResponse(
        @Schema(description = "User identifier", example = "1")
        Long id,
        @Schema(description = "User's full name", example = "John Doe")
        String name,
        @Schema(description = "Unique email address", example = "john.doe@example.com")
        String email,
        @Schema(description = "Age in years", example = "25")
        Integer age
) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getAge());
    }
}
