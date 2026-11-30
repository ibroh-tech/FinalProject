package com.example.sampleapi.product;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ProductResponse", description = "Product returned by the API")
public record ProductResponse(
        @Schema(description = "Product identifier", example = "1")
        Long id,
        @Schema(description = "Product name", example = "Keyboard")
        String name,
        @Schema(description = "Product description", example = "Mechanical keyboard")
        String description,
        @Schema(description = "Unit price", example = "49.99")
        BigDecimal price,
        @Schema(description = "Available stock", example = "10")
        Integer stock
) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getStock());
    }
}
