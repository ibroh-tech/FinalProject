package com.example.sampleapi.order;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(name = "OrderUpdateRequest", description = "Full replacement of an order's quantity and status")
public record OrderUpdateRequest(
        @Schema(description = "New quantity; can only change while the order is PENDING",
                example = "5", minimum = "1", maximum = "1000")
        @NotNull(message = "quantity is required")
        @Min(value = 1, message = "quantity must be at least 1")
        @Max(value = 1000, message = "quantity must be at most 1000")
        Integer quantity,

        @Schema(description = "Target status; only allowed transitions are accepted", example = "PAID")
        @NotNull(message = "status is required")
        OrderStatus status
) {
}
