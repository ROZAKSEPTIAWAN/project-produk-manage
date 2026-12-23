package com.example.productmanagement.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record ProductRequest(
        @NotBlank(message = "Product name is required")
        @Size(max = 150, message = "Name must not exceed 150 characters")
        String name,
        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        String description,
        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.00", message = "Price cannot be negative")
        @Digits(integer = 12, fraction = 2, message = "Price must have at most 12 whole digits and 2 decimal places")
        BigDecimal price
) {}
