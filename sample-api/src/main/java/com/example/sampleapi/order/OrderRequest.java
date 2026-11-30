package com.example.sampleapi.order;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(name = "OrderRequest", description = "Payload for creating an order")
public record OrderRequest(
        @Schema(description = "Identifier of an existing user", example = "1")
        @NotNull(message = "userId is required")
        Long userId,

        @Schema(description = "Identifier of an existing product", example = "2")
        @NotNull(message = "productId is required")
        Long productId,

        @Schema(description = "Quantity ordered", example = "3", minimum = "1", maximum = "1000")
        @NotNull(message = "quantity is required")
        @Min(value = 1, message = "quantity must be at least 1")
        @Max(value = 1000, message = "quantity must be at most 1000")
        Integer quantity
) {
}
