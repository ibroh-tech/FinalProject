package com.example.sampleapi.order;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Order lifecycle status: PENDING, PAID, SHIPPED, or CANCELLED", example = "PENDING")
public enum OrderStatus {
    PENDING,
    PAID,
    SHIPPED,
    CANCELLED
}
