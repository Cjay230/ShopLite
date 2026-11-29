package com.shoplite.catalog;

import com.shoplite.AbstractIntegrationTest;
import com.shoplite.dto.ProductRequest;
import com.shoplite.entity.Cart;
import com.shoplite.entity.CartItem;
import com.shoplite.entity.Category;
import com.shoplite.entity.Customer;
import com.shoplite.entity.Order;
import com.shoplite.entity.OrderItem;
import com.shoplite.entity.Product;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductApiTest extends AbstractIntegrationTest {

    @Test
    void createProduct_returns201_withCategoryName() throws Exception {
        Category category = createCategory();
        ProductRequest request = new ProductRequest("Mouse", "Wireless", new BigDecimal("19.99"), 10, category.getId());

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(request)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.price").value(19.99))
                .andExpect(jsonPath("$.categoryId").value(category.getId()))
                .andExpect(jsonPath("$.categoryName").value(category.getName()));
    }

    // Rule 2: valid inputs

    @Test
    void createProduct_negativePrice_returns400() throws Exception {
        Category category = createCategory();
        ProductRequest request = new ProductRequest("Mouse", null, new BigDecimal("-1.00"), 10, category.getId());

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(containsString("price")));

        assertThat(productRepository.count()).isZero();
    }

    @Test
    void createProduct_negativeStock_andMissingName_listsEveryBadField() throws Exception {
        Category category = createCategory();
        ProductRequest request = new ProductRequest("", null, new BigDecimal("5.00"), -3, category.getId());

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("name")))
                .andExpect(jsonPath("$.message").value(containsString("stockQuantity")));
    }

    @Test
    void createProduct_unknownCategory_returns404() throws Exception {
        ProductRequest request = new ProductRequest("Mouse", null, new BigDecimal("5.00"), 1, 999_999L);

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Category 999999 not found"));
    }

    @Test
    void getProduct_returns200() throws Exception {
        Product product = createProduct("12.50", 3);

        mockMvc.perform(get("/api/products/{id}", product.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(product.getName()))
                .andExpect(jsonPath("$.stockQuantity").value(3));
    }

    @Test
    void updateProduct_replacesAllFields() throws Exception {
        Product product = createProduct("12.50", 3);
        Category newCategory = createCategory();
        ProductRequest request = new ProductRequest("New name", "New desc", new BigDecimal("15.00"), 7, newCategory.getId());

        mockMvc.perform(put("/api/products/{id}", product.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New name"))
                .andExpect(jsonPath("$.price").value(15.00))
                .andExpect(jsonPath("$.stockQuantity").value(7))
                .andExpect(jsonPath("$.categoryId").value(newCategory.getId()));
    }

    // Rule 8: clear errors, same JSON shape for every status

    @Test
    void unknownProduct_returns404_withStatusErrorMessagePath() throws Exception {
        mockMvc.perform(get("/api/products/{id}", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Product 999999 not found"))
                .andExpect(jsonPath("$.path").value("/api/products/999999"));
    }

    @Test
    void malformedJson_returns400_withSameShape() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"Mouse\", \"price\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.path").value("/api/products"));
    }

    @Test
    void nonNumericId_returns400_withSameShape() throws Exception {
        mockMvc.perform(get("/api/products/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(containsString("'id'")))
                .andExpect(jsonPath("$.path").value("/api/products/abc"));
    }

    @Test
    void businessRuleBreak_returns409_withSameShape() throws Exception {
        Category category = createCategory();
        createProduct(category, "10.00", 1);

        mockMvc.perform(delete("/api/categories/{id}", category.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.path").value("/api/categories/" + category.getId()));
    }

    // Rule 7: safe deletes

    @Test
    void deleteProduct_inAnOrder_returns409() throws Exception {
        Product product = createProduct("10.00", 5);
        Customer customer = createCustomer();
        Order order = orderRepository.save(new Order(customer));
        orderItemRepository.save(new OrderItem(order, product, 1, product.getPrice()));

        mockMvc.perform(delete("/api/products/{id}", product.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("set its stock to 0 instead")));

        assertThat(productRepository.existsById(product.getId())).isTrue();
    }

    @Test
    void deleteProduct_notOrdered_returns204() throws Exception {
        Product product = createProduct("10.00", 5);

        mockMvc.perform(delete("/api/products/{id}", product.getId()))
                .andExpect(status().isNoContent());

        assertThat(productRepository.existsById(product.getId())).isFalse();
    }

    @Test
    void deleteProduct_inSomeonesCart_removesCartLineToo() throws Exception {
        Product product = createProduct("10.00", 5);
        Customer customer = createCustomer();
        Cart cart = cartRepository.findByCustomerId(customer.getId()).orElseThrow();
        cartItemRepository.save(new CartItem(cart, product, 2));

        mockMvc.perform(delete("/api/products/{id}", product.getId()))
                .andExpect(status().isNoContent());

        assertThat(cartItemRepository.count()).isZero();
        assertThat(productRepository.existsById(product.getId())).isFalse();
    }

    @Test
    void deleteProduct_unknownId_returns404() throws Exception {
        mockMvc.perform(delete("/api/products/{id}", 999_999))
                .andExpect(status().isNotFound());
    }
}
