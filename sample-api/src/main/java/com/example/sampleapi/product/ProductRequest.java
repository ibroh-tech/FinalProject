package com.example.sampleapi.product;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(name = "ProductRequest", description = "Payload for creating or replacing a product")
public record ProductRequest(
        @Schema(description = "Product name", example = "Keyboard", maxLength = 120)
        @NotBlank(message = "name must not be blank")
        @Size(max = 120, message = "name must be at most 120 characters")
        String name,

        @Schema(description = "Optional product description; blank becomes null",
                example = "Mechanical keyboard", maxLength = 500)
        @Size(max = 500, message = "description must be at most 500 characters")
        String description,

        @Schema(description = "Unit price, at least 0", example = "49.99", minimum = "0.00")
        @NotNull(message = "price is required")
        @DecimalMin(value = "0.00", message = "price must not be negative")
        @Digits(integer = 8, fraction = 2, message = "price must have at most 8 integer and 2 decimal digits")
        BigDecimal price,

        @Schema(description = "Available stock, at least 0", example = "10", minimum = "0")
        @NotNull(message = "stock is required")
        @Min(value = 0, message = "stock must not be negative")
        Integer stock
) {
}
