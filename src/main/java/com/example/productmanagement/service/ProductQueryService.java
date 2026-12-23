package com.example.productmanagement.service;

import com.example.productmanagement.dto.ProductPage;
import com.example.productmanagement.dto.ProductSearch;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
public class ProductQueryService {

    private final ProductService productService;

    public ProductQueryService(ProductService productService) {
        this.productService = productService;
    }

    // Run the database query on a worker thread.
    @Async("productExecutor")
    public CompletableFuture<ProductPage> search(ProductSearch search) {
        return CompletableFuture.completedFuture(productService.search(search));
    }
}
