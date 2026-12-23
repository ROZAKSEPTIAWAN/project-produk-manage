package com.example.productmanagement.dto;

import com.example.productmanagement.entity.Product;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductResponse(
        Integer id,
        String name,
        String description,
        BigDecimal price,
        Instant createdAt
) {
    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getCreatedAt()
        );
    }
}
