package com.shoplite.order;

import com.shoplite.AbstractIntegrationTest;
import com.shoplite.dto.AddCartItemRequest;
import com.shoplite.entity.Customer;
import com.shoplite.entity.Product;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rule 4: atomic checkout. */
class CheckoutApiTest extends AbstractIntegrationTest {

    private void addToCart(Customer customer, Product product, int quantity) throws Exception {
        mockMvc.perform(post("/api/customers/{id}/cart/items", customer.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AddCartItemRequest(product.getId(), quantity))))
                .andExpect(status().isCreated());
    }

    private int stockOf(Product product) {
        return productRepository.findById(product.getId()).orElseThrow().getStockQuantity();
    }

    @Test
    void checkout_emptyCart_returns409() throws Exception {
        Customer customer = createCustomer();

        mockMvc.perform(post("/api/customers/{id}/checkout", customer.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Cart is empty"));

        assertThat(orderRepository.count()).isZero();
    }

    @Test
    void checkout_oneLineLacksStock_returns409_andChangesNothing() throws Exception {
        Customer customer = createCustomer();
        Product enough = createProduct("10.00", 5);
        Product scarce = createProduct("20.00", 3);
        addToCart(customer, enough, 2);
        addToCart(customer, scarce, 3);

        // Someone else buys the scarce product after it went into this cart.
        Product reloaded = productRepository.findById(scarce.getId()).orElseThrow();
        reloaded.setStockQuantity(1);
        productRepository.save(reloaded);

        mockMvc.perform(post("/api/customers/{id}/checkout", customer.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Not enough stock for '" + scarce.getName() + "' (requested 3, available 1)"));

        // Nothing changed: no stock taken from the other line, no order, cart still full.
        assertThat(stockOf(enough)).isEqualTo(5);
        assertThat(stockOf(scarce)).isEqualTo(1);
        assertThat(orderRepository.count()).isZero();
        assertThat(orderItemRepository.count()).isZero();
        mockMvc.perform(get("/api/customers/{id}/cart", customer.getId()))
                .andExpect(jsonPath("$.items", hasSize(2)));
    }

    @Test
    void checkout_severalLinesLackStock_namesAllOfThem() throws Exception {
        Customer customer = createCustomer();
        Product a = createProduct("1.00", 2);
        Product b = createProduct("1.00", 2);
        addToCart(customer, a, 2);
        addToCart(customer, b, 2);
        for (Product p : new Product[] {a, b}) {
            Product reloaded = productRepository.findById(p.getId()).orElseThrow();
            reloaded.setStockQuantity(0);
            productRepository.save(reloaded);
        }

        mockMvc.perform(post("/api/customers/{id}/checkout", customer.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString(a.getName())))
                .andExpect(jsonPath("$.message").value(containsString(b.getName())));
    }

    @Test
    void checkout_success_reducesStock_createsOrder_emptiesCart() throws Exception {
        Customer customer = createCustomer();
        Product mouse = createProduct("19.99", 5);
        Product cable = createProduct("4.50", 10);
        addToCart(customer, mouse, 3);
        addToCart(customer, cable, 2);

        mockMvc.perform(post("/api/customers/{id}/checkout", customer.getId()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        endsWith("/api/orders/" + orderRepository.findAll().get(0).getId())))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.customerId").value(customer.getId()))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.total").value(68.97)); // 59.97 + 9.00

        assertThat(stockOf(mouse)).isEqualTo(2);
        assertThat(stockOf(cable)).isEqualTo(8);
        assertThat(orderRepository.count()).isEqualTo(1);
        assertThat(orderItemRepository.count()).isEqualTo(2);
        assertThat(cartItemRepository.count()).isZero();
        mockMvc.perform(get("/api/customers/{id}/cart", customer.getId()))
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void checkout_unknownCustomer_returns404() throws Exception {
        mockMvc.perform(post("/api/customers/{id}/checkout", 999_999))
                .andExpect(status().isNotFound());
    }
}
