package com.example.sampleapi.order;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "OrderResponse", description = "Order returned by the API")
public record OrderResponse(
        @Schema(description = "Order identifier", example = "1")
        Long id,
        @Schema(description = "User identifier", example = "1")
        Long userId,
        @Schema(description = "Product identifier", example = "2")
        Long productId,
        @Schema(description = "Quantity ordered", example = "3")
        Integer quantity,
        @Schema(description = "Product price captured when the order was created", example = "49.99")
        BigDecimal unitPrice,
        @Schema(description = "unitPrice multiplied by quantity", example = "149.97")
        BigDecimal totalPrice,
        @Schema(description = "Current lifecycle status", example = "PENDING")
        OrderStatus status
) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getUserId(),
                order.getProductId(),
                order.getQuantity(),
                order.getUnitPrice(),
                order.getTotalPrice(),
                order.getStatus());
    }
}
