package com.shoplite.catalog;

import com.shoplite.AbstractIntegrationTest;
import com.shoplite.entity.Category;
import com.shoplite.entity.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductSearchTest extends AbstractIntegrationTest {

    private Category electronics;
    private Category books;

    @BeforeEach
    void seed() {
        electronics = categoryRepository.save(new Category("Electronics"));
        books = categoryRepository.save(new Category("Books"));
        productRepository.save(new Product("Wireless Mouse", null, new BigDecimal("19.99"), 5, electronics));
        productRepository.save(new Product("Gaming Mouse", null, new BigDecimal("49.99"), 5, electronics));
        productRepository.save(new Product("Keyboard", null, new BigDecimal("74.50"), 5, electronics));
        productRepository.save(new Product("Clean Code", null, new BigDecimal("32.00"), 5, books));
    }

    @Test
    void search_byPartialName_isCaseInsensitive() throws Exception {
        mockMvc.perform(get("/api/products").param("name", "MOUSE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void search_byCategory() throws Exception {
        mockMvc.perform(get("/api/products").param("categoryId", books.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].name").value("Clean Code"));
    }

    @Test
    void search_byPriceRange_isInclusive() throws Exception {
        mockMvc.perform(get("/api/products").param("minPrice", "19.99").param("maxPrice", "49.99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)));
    }

    @Test
    void search_combinesAllFilters() throws Exception {
        mockMvc.perform(get("/api/products")
                        .param("name", "mouse")
                        .param("categoryId", electronics.getId().toString())
                        .param("maxPrice", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].name").value("Wireless Mouse"));
    }

    @Test
    void search_paginatesAndSortsByPriceDesc() throws Exception {
        mockMvc.perform(get("/api/products").param("page", "0").param("size", "2").param("sort", "price,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].name").value("Keyboard"))
                .andExpect(jsonPath("$.content[1].name").value("Gaming Mouse"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void search_secondPage() throws Exception {
        mockMvc.perform(get("/api/products").param("page", "1").param("size", "3").param("sort", "price,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].name").value("Keyboard"));
    }

    @Test
    void search_minPriceAboveMaxPrice_returns400() throws Exception {
        mockMvc.perform(get("/api/products").param("minPrice", "50").param("maxPrice", "10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("minPrice")));
    }

    @Test
    void search_unknownSortField_returns400() throws Exception {
        mockMvc.perform(get("/api/products").param("sort", "colour,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("colour")));
    }

    @Test
    void search_nonNumericPrice_returns400() throws Exception {
        mockMvc.perform(get("/api/products").param("minPrice", "cheap"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("minPrice")));
    }
}
