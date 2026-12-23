package com.example.productmanagement.service;

import com.example.productmanagement.dto.ProductPage;
import com.example.productmanagement.dto.ProductRequest;
import com.example.productmanagement.dto.ProductResponse;
import com.example.productmanagement.dto.ProductSearch;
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
    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    @Cacheable("productSearch")
    public ProductPage search(ProductSearch search) {
        validateSearch(search);

        Sort sort = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        PageRequest pageable = PageRequest.of(search.page(), search.size(), sort);
        Page<ProductResponse> result = productRepository.findAll(buildSpecification(search), pageable)
                .map(ProductResponse::from);

        return new ProductPage(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    @Cacheable("product")
    public ProductResponse get(Integer id) {
        Product product = findProduct(id);
        return ProductResponse.from(product);
    }

    @Transactional
    @CacheEvict(cacheNames = {"product", "productSearch"}, allEntries = true)
    public ProductResponse create(ProductRequest request) {
        Product product = new Product(
                request.name().trim(),
                normalizeDescription(request.description()),
                request.price()
        );
        Product savedProduct = productRepository.save(product);

        log.info("Created product id={}", savedProduct.getId());
        return ProductResponse.from(savedProduct);
    }

    @Transactional
    @CacheEvict(cacheNames = {"product", "productSearch"}, allEntries = true)
    public ProductResponse update(Integer id, ProductRequest request) {
        Product product = findProduct(id);
        product.update(
                request.name().trim(),
                normalizeDescription(request.description()),
                request.price()
        );

        log.info("Updated product id={}", id);
        return ProductResponse.from(product);
    }

    @Transactional
    @CacheEvict(cacheNames = {"product", "productSearch"}, allEntries = true)
    public void delete(Integer id) {
        Product product = findProduct(id);
        productRepository.delete(product);
        log.info("Deleted product id={}", id);
    }

    private Product findProduct(Integer id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private String normalizeDescription(String description) {
        return description == null ? "" : description.trim();
    }

    private void validateSearch(ProductSearch search) {
        BigDecimal minPrice = search.minPrice();
        BigDecimal maxPrice = search.maxPrice();

        boolean invalidPage = search.page() < 0 || search.page() > 100_000
                || search.size() < 1 || search.size() > 100;
        boolean invalidName = search.name() != null && search.name().length() > 150;
        boolean invalidPrice = (minPrice != null && minPrice.signum() < 0)
                || (maxPrice != null && maxPrice.signum() < 0)
                || (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0);

        if (invalidPage || invalidName || invalidPrice) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid search name, price range or pagination");
        }
    }

    private Specification<Product> buildSpecification(ProductSearch search) {
        return (root, query, cb) -> {
            List<Predicate> filters = new ArrayList<>();

            if (search.name() != null && !search.name().isBlank()) {
                String name = search.name().trim().toLowerCase(Locale.ROOT);
                filters.add(cb.like(cb.lower(root.get("name")), "%" + escapeLike(name) + "%", '\\'));
            }

            if (search.minPrice() != null) {
                filters.add(cb.greaterThanOrEqualTo(root.get("price"), search.minPrice()));
            }

            if (search.maxPrice() != null) {
                filters.add(cb.lessThanOrEqualTo(root.get("price"), search.maxPrice()));
            }

            return cb.and(filters.toArray(new Predicate[0]));
        };
    }

    private String escapeLike(String value) {
        // Treat % and _ entered by the user as literal characters.
        return value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
