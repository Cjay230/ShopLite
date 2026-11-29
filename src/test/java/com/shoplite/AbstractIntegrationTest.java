package com.shoplite;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shoplite.entity.Cart;
import com.shoplite.entity.Category;
import com.shoplite.entity.Customer;
import com.shoplite.entity.Product;
import com.shoplite.repository.CartItemRepository;
import com.shoplite.repository.CartRepository;
import com.shoplite.repository.CategoryRepository;
import com.shoplite.repository.CustomerRepository;
import com.shoplite.repository.OrderItemRepository;
import com.shoplite.repository.OrderRepository;
import com.shoplite.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Shared base for every integration test: real Spring context, real H2 database, real HTTP layer via MockMvc.
 * Abstract: it is never run by itself, only extended.
 * No @Transactional on purpose, so each request commits exactly like in production.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    private static final AtomicInteger COUNTER = new AtomicInteger();

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected CategoryRepository categoryRepository;

    @Autowired
    protected ProductRepository productRepository;

    @Autowired
    protected CustomerRepository customerRepository;

    @Autowired
    protected CartRepository cartRepository;

    @Autowired
    protected CartItemRepository cartItemRepository;

    @Autowired
    protected OrderRepository orderRepository;

    @Autowired
    protected OrderItemRepository orderItemRepository;

    /** Children before parents, so no foreign key is ever violated. */
    @BeforeEach
    void cleanDatabase() {
        orderItemRepository.deleteAllInBatch();
        orderRepository.deleteAllInBatch();
        cartItemRepository.deleteAllInBatch();
        cartRepository.deleteAllInBatch();
        customerRepository.deleteAllInBatch();
        productRepository.deleteAllInBatch();
        categoryRepository.deleteAllInBatch();
    }

    protected Category createCategory() {
        return categoryRepository.save(new Category("Category " + COUNTER.incrementAndGet()));
    }

    protected Product createProduct(String price, int stock) {
        return createProduct(createCategory(), price, stock);
    }

    protected Product createProduct(Category category, String price, int stock) {
        return productRepository.save(new Product(
                "Product " + COUNTER.incrementAndGet(), "Test product", new BigDecimal(price), stock, category));
    }

    /** A customer with an empty cart, the same state POST /api/customers leaves behind. */
    protected Customer createCustomer() {
        int n = COUNTER.incrementAndGet();
        Customer customer = customerRepository.save(new Customer("Customer " + n, "customer" + n + "@test.com"));
        cartRepository.save(new Cart(customer));
        return customer;
    }

    protected String json(Object body) throws Exception {
        return objectMapper.writeValueAsString(body);
    }
}
