package com.shoplite.cart;

import com.shoplite.AbstractIntegrationTest;
import com.shoplite.dto.AddCartItemRequest;
import com.shoplite.dto.UpdateCartItemRequest;
import com.shoplite.entity.Customer;
import com.shoplite.entity.Product;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CartApiTest extends AbstractIntegrationTest {

    private void addToCart(Customer customer, Product product, int quantity) throws Exception {
        mockMvc.perform(post("/api/customers/{id}/cart/items", customer.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AddCartItemRequest(product.getId(), quantity))))
                .andExpect(status().isCreated());
    }

    // Rule 1: server-side calculation

    @Test
    void addToCart_ignoresClientPrice_andComputesSubtotalFromDatabase() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("25.00", 10);

        // A client trying to set its own price, subtotal and total: all must be ignored.
        String body = """
                {"productId": %d, "quantity": 2, "price": 0.01, "unitPrice": 0.01, "subtotal": 0.02, "total": 0.02}
                """.formatted(product.getId());

        mockMvc.perform(post("/api/customers/{id}/cart/items", customer.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].unitPrice").value(25.00))
                .andExpect(jsonPath("$.items[0].subtotal").value(50.00))
                .andExpect(jsonPath("$.total").value(50.00));
    }

    @Test
    void cart_usesCurrentProductPrice() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("10.00", 10);
        addToCart(customer, product, 1);

        product.setPrice(new BigDecimal("12.50"));
        productRepository.save(product);

        mockMvc.perform(get("/api/customers/{id}/cart", customer.getId()))
                .andExpect(jsonPath("$.items[0].unitPrice").value(12.50))
                .andExpect(jsonPath("$.total").value(12.50));
    }

    // Rule 2: valid inputs

    @Test
    void addToCart_zeroQuantity_returns400() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("5.00", 10);

        mockMvc.perform(post("/api/customers/{id}/cart/items", customer.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AddCartItemRequest(product.getId(), 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("quantity")));
    }

    @Test
    void addToCart_missingProductId_returns400() throws Exception {
        Customer customer = createCustomer();

        mockMvc.perform(post("/api/customers/{id}/cart/items", customer.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": 1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("productId")));
    }

    @Test
    void addToCart_moreThanStock_returns409() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("5.00", 2);

        mockMvc.perform(post("/api/customers/{id}/cart/items", customer.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AddCartItemRequest(product.getId(), 3))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Not enough stock for '" + product.getName() + "': requested 3, available 2"));

        assertThat(cartItemRepository.count()).isZero();
    }

    @Test
    void addToCart_mergedQuantityMoreThanStock_returns409_andKeepsOldQuantity() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("5.00", 3);
        addToCart(customer, product, 2);

        mockMvc.perform(post("/api/customers/{id}/cart/items", customer.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AddCartItemRequest(product.getId(), 2))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("requested 4, available 3")));

        mockMvc.perform(get("/api/customers/{id}/cart", customer.getId()))
                .andExpect(jsonPath("$.items[0].quantity").value(2));
    }

    @Test
    void addToCart_unknownProduct_returns404() throws Exception {
        Customer customer = createCustomer();

        mockMvc.perform(post("/api/customers/{id}/cart/items", customer.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AddCartItemRequest(999_999L, 1))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Product 999999 not found"));
    }

    @Test
    void cart_unknownCustomer_returns404() throws Exception {
        mockMvc.perform(get("/api/customers/{id}/cart", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Customer 999999 not found"));
    }

    // Merge

    @Test
    void addSameProductTwice_mergesIntoOneLine() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("4.00", 10);
        addToCart(customer, product, 1);
        addToCart(customer, product, 2);

        mockMvc.perform(get("/api/customers/{id}/cart", customer.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.total").value(12.00));
    }

    // Rule 3: money as BigDecimal

    @Test
    void cartTotal_19_99_times3_isExactly59_97() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("19.99", 10);

        MvcResult result = mockMvc.perform(post("/api/customers/{id}/cart/items", customer.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AddCartItemRequest(product.getId(), 3))))
                .andExpect(status().isCreated())
                .andReturn();

        BigDecimal total = new BigDecimal(objectMapper.readTree(result.getResponse().getContentAsString())
                .get("total").asText());
        assertThat(total.compareTo(new BigDecimal("59.97"))).isZero();
    }

    // Update and remove

    @Test
    void updateQuantity_returns200_withNewTotal() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("3.00", 10);
        addToCart(customer, product, 1);

        mockMvc.perform(put("/api/customers/{id}/cart/items/{pid}", customer.getId(), product.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new UpdateCartItemRequest(5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(5))
                .andExpect(jsonPath("$.total").value(15.00));
    }

    @Test
    void updateQuantity_moreThanStock_returns409() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("3.00", 4);
        addToCart(customer, product, 1);

        mockMvc.perform(put("/api/customers/{id}/cart/items/{pid}", customer.getId(), product.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new UpdateCartItemRequest(5))))
                .andExpect(status().isConflict());
    }

    @Test
    void updateQuantity_productNotInCart_returns404() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("3.00", 4);

        mockMvc.perform(put("/api/customers/{id}/cart/items/{pid}", customer.getId(), product.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new UpdateCartItemRequest(1))))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateQuantity_zero_returns400() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("3.00", 4);
        addToCart(customer, product, 1);

        mockMvc.perform(put("/api/customers/{id}/cart/items/{pid}", customer.getId(), product.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new UpdateCartItemRequest(0))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void removeItem_returns204_andEmptiesLine() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("3.00", 4);
        addToCart(customer, product, 1);

        mockMvc.perform(delete("/api/customers/{id}/cart/items/{pid}", customer.getId(), product.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/customers/{id}/cart", customer.getId()))
                .andExpect(jsonPath("$.items", hasSize(0)));
        assertThat(cartItemRepository.count()).isZero();
    }

    @Test
    void removeItem_productNotInCart_returns404() throws Exception {
        Customer customer = createCustomer();

        mockMvc.perform(delete("/api/customers/{id}/cart/items/{pid}", customer.getId(), 999_999))
                .andExpect(status().isNotFound());
    }
}
