package com.example.productmanagement.dto;

import java.math.BigDecimal;

public record ProductSearch(
        String name,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        int page,
        int size
) {
}
