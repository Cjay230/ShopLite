package com.shoplite.order;

import com.shoplite.AbstractIntegrationTest;
import com.shoplite.dto.AddCartItemRequest;
import com.shoplite.entity.Customer;
import com.shoplite.entity.Product;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rule 5 (price history) and rule 6 (workflow). */
class OrderApiTest extends AbstractIntegrationTest {

    /** Puts the product in the cart through the API, checks out, and returns the new order id. */
    private long placeOrder(Customer customer, Product product, int quantity) throws Exception {
        mockMvc.perform(post("/api/customers/{id}/cart/items", customer.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AddCartItemRequest(product.getId(), quantity))))
                .andExpect(status().isCreated());
        MvcResult result = mockMvc.perform(post("/api/customers/{id}/checkout", customer.getId()))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private int stockOf(Product product) {
        return productRepository.findById(product.getId()).orElseThrow().getStockQuantity();
    }

    // Rule 5: price history

    @Test
    void priceChangeAfterCheckout_doesNotChangeOldOrder() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("19.99", 10);
        long orderId = placeOrder(customer, product, 3);

        Product reloaded = productRepository.findById(product.getId()).orElseThrow();
        reloaded.setPrice(new BigDecimal("99.00"));
        productRepository.save(reloaded);

        mockMvc.perform(get("/api/orders/{id}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].unitPrice").value(19.99))
                .andExpect(jsonPath("$.items[0].subtotal").value(59.97))
                .andExpect(jsonPath("$.total").value(59.97));
    }

    // Reading orders

    @Test
    void getOrder_unknownId_returns404() throws Exception {
        mockMvc.perform(get("/api/orders/{id}", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Order 999999 not found"));
    }

    @Test
    void orderHistory_isNewestFirst() throws Exception {
        Customer customer = createCustomer();
        Product product = createProduct("5.00", 10);
        long first = placeOrder(customer, product, 1);
        long second = placeOrder(customer, product, 2);

        mockMvc.perform(get("/api/customers/{id}/orders", customer.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(second))
                .andExpect(jsonPath("$[1].id").value(first));
    }

    @Test
    void orderHistory_onlyShowsThatCustomersOrders() throws Exception {
        Customer alice = createCustomer();
        Customer bob = createCustomer();
        Product product = createProduct("5.00", 10);
        placeOrder(alice, product, 1);

        mockMvc.perform(get("/api/customers/{id}/orders", bob.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void orderHistory_unknownCustomer_returns404() throws Exception {
        mockMvc.perform(get("/api/customers/{id}/orders", 999_999))
                .andExpect(status().isNotFound());
    }

    // Rule 6: workflow

    @Test
    void ship_placedOrder_returns200() throws Exception {
        long orderId = placeOrder(createCustomer(), createProduct("5.00", 10), 1);

        mockMvc.perform(post("/api/orders/{id}/ship", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHIPPED"));
    }

    @Test
    void ship_cancelledOrder_returns409() throws Exception {
        long orderId = placeOrder(createCustomer(), createProduct("5.00", 10), 1);
        mockMvc.perform(post("/api/orders/{id}/cancel", orderId)).andExpect(status().isOk());

        mockMvc.perform(post("/api/orders/{id}/ship", orderId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("status is CANCELLED")));
    }

    @Test
    void ship_twice_returns409() throws Exception {
        long orderId = placeOrder(createCustomer(), createProduct("5.00", 10), 1);
        mockMvc.perform(post("/api/orders/{id}/ship", orderId)).andExpect(status().isOk());

        mockMvc.perform(post("/api/orders/{id}/ship", orderId))
                .andExpect(status().isConflict());
    }

    @Test
    void cancel_shippedOrder_returns409() throws Exception {
        Product product = createProduct("5.00", 10);
        long orderId = placeOrder(createCustomer(), product, 4);
        mockMvc.perform(post("/api/orders/{id}/ship", orderId)).andExpect(status().isOk());

        mockMvc.perform(post("/api/orders/{id}/cancel", orderId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("status is SHIPPED")));

        assertThat(stockOf(product)).isEqualTo(6); // stock not given back
    }

    @Test
    void cancel_restoresStock() throws Exception {
        Product product = createProduct("5.00", 5);
        long orderId = placeOrder(createCustomer(), product, 3);
        assertThat(stockOf(product)).isEqualTo(2);

        mockMvc.perform(post("/api/orders/{id}/cancel", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(stockOf(product)).isEqualTo(5);
    }

    @Test
    void cancel_twice_returns409_andRestoresStockOnlyOnce() throws Exception {
        Product product = createProduct("5.00", 5);
        long orderId = placeOrder(createCustomer(), product, 3);
        mockMvc.perform(post("/api/orders/{id}/cancel", orderId)).andExpect(status().isOk());

        mockMvc.perform(post("/api/orders/{id}/cancel", orderId))
                .andExpect(status().isConflict());

        assertThat(stockOf(product)).isEqualTo(5);
    }

    @Test
    void ship_unknownOrder_returns404() throws Exception {
        mockMvc.perform(post("/api/orders/{id}/ship", 999_999))
                .andExpect(status().isNotFound());
    }
}
