package com.example.productmanagement.controller;

import com.example.productmanagement.dto.ProductPage;
import com.example.productmanagement.dto.ProductResponse;
import com.example.productmanagement.dto.ProductSearch;
import com.example.productmanagement.exception.ApiException;
import com.example.productmanagement.exception.ApiExceptionHandler;
import com.example.productmanagement.service.ProductQueryService;
import com.example.productmanagement.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductControllerTest {

    private ProductService productService;
    private ProductQueryService productQueryService;
    private MockMvc mvc;

    private static final String PRODUCT_JSON = """
            {"name":"Coffee","description":"Beans","price":20.50}
            """;
    private static final ProductResponse PRODUCT = new ProductResponse(1, "Coffee", "Beans",
            new BigDecimal("20.50"), Instant.parse("2026-01-01T00:00:00Z"));

    @BeforeEach
    void setUp() {
        productService = mock(ProductService.class);
        productQueryService = mock(ProductQueryService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ProductController(productService, productQueryService))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    void createsProduct() throws Exception {
        when(productService.create(any())).thenReturn(PRODUCT);
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(PRODUCT_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/products/1"))
                .andExpect(jsonPath("$.name").value("Coffee"));
    }

    @Test
    void rejectsInvalidProduct() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"price\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.price").exists());
        verifyNoInteractions(productService);
    }

    @Test
    void retrievesProduct() throws Exception {
        when(productService.get(1)).thenReturn(PRODUCT);
        mvc.perform(get("/api/products/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void returnsNotFound() throws Exception {
        when(productService.get(9)).thenThrow(new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        mvc.perform(get("/api/products/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Product not found"));
    }

    @Test
    void updatesAndDeletes() throws Exception {
        when(productService.update(eq(1), any())).thenReturn(PRODUCT);
        mvc.perform(put("/api/products/1").contentType(MediaType.APPLICATION_JSON).content(PRODUCT_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
        mvc.perform(delete("/api/products/1"))
                .andExpect(status().isNoContent());
        verify(productService).delete(1);
    }

    @Test
    void searchesAsynchronously() throws Exception {
        when(productQueryService.search(any())).thenReturn(CompletableFuture.completedFuture(
                new ProductPage(List.of(PRODUCT), 0, 10, 1, 1)));
        MvcResult result = mvc.perform(get("/api/products").param("name", "coffee")
                        .param("minPrice", "10").param("maxPrice", "30"))
                .andExpect(request().asyncStarted()).andReturn();
        mvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Coffee"));
        verify(productQueryService).search(new ProductSearch("coffee", new BigDecimal("10"), new BigDecimal("30"), 0, 10));
    }

    @Test
    void rejectsMalformedSearch() throws Exception {
        mvc.perform(get("/api/products").param("minPrice", "abc"))
                .andExpect(status().isBadRequest());
    }
}
