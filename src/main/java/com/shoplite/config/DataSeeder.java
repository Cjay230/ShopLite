package com.shoplite.config;

import com.shoplite.entity.Category;
import com.shoplite.entity.Product;
import com.shoplite.repository.CategoryRepository;
import com.shoplite.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Demo data for Postman and the live demo. Skipped in tests (profile "test") and when data already exists. */
@Component
@Profile("!test")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public DataSeeder(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (categoryRepository.count() > 0) {
            return;
        }
        Category electronics = categoryRepository.save(new Category("Electronics"));
        Category books = categoryRepository.save(new Category("Books"));
        Category home = categoryRepository.save(new Category("Home"));

        productRepository.saveAll(List.of(
                new Product("Wireless Mouse", "Ergonomic 2.4 GHz mouse", new BigDecimal("19.99"), 50, electronics),
                new Product("Mechanical Keyboard", "Tenkeyless, brown switches", new BigDecimal("74.50"), 20, electronics),
                new Product("USB-C Hub", "7-in-1 adapter with HDMI", new BigDecimal("34.99"), 2, electronics),
                new Product("Clean Code", "Robert C. Martin", new BigDecimal("32.00"), 15, books),
                new Product("Effective Java", "Joshua Bloch, 3rd edition", new BigDecimal("45.90"), 10, books),
                new Product("Head First Design Patterns", "2nd edition", new BigDecimal("39.95"), 8, books),
                new Product("Desk Lamp", "LED, adjustable brightness", new BigDecimal("24.75"), 30, home),
                new Product("Coffee Mug", "Ceramic, 350 ml", new BigDecimal("8.99"), 100, home)));

        log.info("Seeded 3 categories and 8 products (USB-C Hub has stock 2 for the out-of-stock demo)");
    }
}
