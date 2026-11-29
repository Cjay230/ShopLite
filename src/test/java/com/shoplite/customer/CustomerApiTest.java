package com.shoplite.customer;

import com.shoplite.AbstractIntegrationTest;
import com.shoplite.dto.CustomerRequest;
import com.shoplite.entity.Customer;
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

class CustomerApiTest extends AbstractIntegrationTest {

    @Test
    void register_returns201_withLocation_normalizedEmail_andEmptyCart() throws Exception {
        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new CustomerRequest("  Yusuf T  ", "  Yusuf@Example.COM "))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Yusuf T"))
                .andExpect(jsonPath("$.email").value("yusuf@example.com"));

        Customer saved = customerRepository.findAll().get(0);
        assertThat(cartRepository.findByCustomerId(saved.getId())).isPresent();

        mockMvc.perform(get("/api/customers/{id}/cart", saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void register_locationPointsToNewCustomer() throws Exception {
        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new CustomerRequest("Ana", "ana@test.com"))))
                .andExpect(header().string("Location",
                        endsWith("/api/customers/" + customerRepository.findAll().get(0).getId())));
    }

    // Rule 2: valid inputs

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        Customer existing = createCustomer();

        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new CustomerRequest("Someone Else", existing.getEmail().toUpperCase()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString(existing.getEmail())));

        assertThat(customerRepository.count()).isEqualTo(1);
    }

    @Test
    void register_invalidEmail_returns400() throws Exception {
        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new CustomerRequest("Ana", "not-an-email"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("email")));
    }

    @Test
    void register_blankName_returns400() throws Exception {
        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new CustomerRequest("  ", "ana@test.com"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("fullName")));
    }

    @Test
    void listCustomers_returnsAll() throws Exception {
        createCustomer();
        createCustomer();

        mockMvc.perform(get("/api/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void getCustomer_returns200() throws Exception {
        Customer customer = createCustomer();

        mockMvc.perform(get("/api/customers/{id}", customer.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(customer.getId()))
                .andExpect(jsonPath("$.email").value(customer.getEmail()));
    }

    @Test
    void getCustomer_unknownId_returns404() throws Exception {
        mockMvc.perform(get("/api/customers/{id}", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Customer 999999 not found"));
    }
}
