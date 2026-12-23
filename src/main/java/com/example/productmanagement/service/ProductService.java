package com.example.productmanagement.service;

import com.example.productmanagement.dto.*;
import com.example.productmanagement.entity.Product;
import com.example.productmanagement.exception.ApiException;
import com.example.productmanagement.repository.ProductRepository;
import jakarta.persistence.criteria.Predicate;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class ProductService {
    private static final Logger log = LogManager.getLogger(ProductService.class);
    private final ProductRepository products;

    public ProductService(ProductRepository products) {
        this.products = products;
    }

    @Transactional(readOnly = true)
    @Cacheable("productSearch")
    public ProductPage search(ProductSearch search) {
        validateSearch(search);
        PageRequest pageable = PageRequest.of(search.page(), search.size(),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<ProductResponse> result = products.findAll(specification(search), pageable).map(ProductResponse::from);
        return new ProductPage(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    @Cacheable("product")
    public ProductResponse get(Integer id) {
        return ProductResponse.from(requireProduct(id));
    }

    @Transactional
    @CacheEvict(cacheNames = {"product", "productSearch"}, allEntries = true)
    public ProductResponse create(ProductRequest request) {
        Product product = products.save(new Product(request.name().trim(), description(request), request.price()));
        log.info("Created product id={}", product.getId());
        return ProductResponse.from(product);
    }

    @Transactional
    @CacheEvict(cacheNames = {"product", "productSearch"}, allEntries = true)
    public ProductResponse update(Integer id, ProductRequest request) {
        Product product = requireProduct(id);
        product.update(request.name().trim(), description(request), request.price());
        log.info("Updated product id={}", id);
        return ProductResponse.from(product);
    }

    @Transactional
    @CacheEvict(cacheNames = {"product", "productSearch"}, allEntries = true)
    public void delete(Integer id) {
        products.delete(requireProduct(id));
        log.info("Deleted product id={}", id);
    }

    private Product requireProduct(Integer id) {
        return products.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private String description(ProductRequest request) {
        return request.description() == null ? "" : request.description().trim();
    }

    private void validateSearch(ProductSearch search) {
        BigDecimal min = search.minPrice(), max = search.maxPrice();
        if (search.page() < 0 || search.page() > 100_000 || search.size() < 1 || search.size() > 100
                || (search.name() != null && search.name().length() > 150)
                || (min != null && min.signum() < 0) || (max != null && max.signum() < 0)
                || (min != null && max != null && min.compareTo(max) > 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid search name, price range or pagination");
        }
    }

    private Specification<Product> specification(ProductSearch search) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search.name() != null && !search.name().isBlank()) {
                // Escape SQL LIKE wildcards so search matches the literal substring.
                String name = search.name().trim().toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                predicates.add(cb.like(cb.lower(root.get("name")), "%" + name + "%", '\\'));
            }
            if (search.minPrice() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("price"), search.minPrice()));
            }
            if (search.maxPrice() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("price"), search.maxPrice()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
