package com.example.productmanagement.controller;

import com.example.productmanagement.dto.*;
import com.example.productmanagement.service.ProductQueryService;
import com.example.productmanagement.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService products;
    private final ProductQueryService queries;

    public ProductController(ProductService products, ProductQueryService queries) {
        this.products = products;
        this.queries = queries;
    }

    @GetMapping
    public CompletableFuture<ProductPage> search(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return queries.search(new ProductSearch(name, minPrice, maxPrice, page, size));
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable Integer id) {
        return products.get(id);
    }

    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductResponse product = products.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(product.id()).toUri();
        return ResponseEntity.created(location).body(product);
    }

    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable Integer id, @Valid @RequestBody ProductRequest request) {
        return products.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        products.delete(id);
        return ResponseEntity.noContent().build();
    }
}
