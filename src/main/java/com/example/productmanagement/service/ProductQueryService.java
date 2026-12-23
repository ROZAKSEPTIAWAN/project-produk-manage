package com.example.productmanagement.service;

import com.example.productmanagement.dto.ProductPage;
import com.example.productmanagement.dto.ProductSearch;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
public class ProductQueryService {
    private final ProductService products;

    public ProductQueryService(ProductService products) {
        this.products = products;
    }

    // Execute blocking JPA I/O on a bounded worker pool, not the servlet request thread.
    // ProductService starts its transaction inside that worker thread.
    @Async("productExecutor")
    public CompletableFuture<ProductPage> search(ProductSearch search) {
        return CompletableFuture.completedFuture(products.search(search));
    }
}
