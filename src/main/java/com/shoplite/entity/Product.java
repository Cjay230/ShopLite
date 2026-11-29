package com.shoplite.entity;

import com.shoplite.exception.BusinessRuleException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;

@Entity
@Table(name = "product")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int stockQuantity;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    /** Optimistic locking: two concurrent updates of the same product cannot both win. */
    @Version
    private Long version;

    protected Product() {
        // for JPA
    }

    public Product(String name, String description, BigDecimal price, int stockQuantity, Category category) {
        this.name = name;
        this.description = description;
        this.price = price;
        this.stockQuantity = stockQuantity;
        this.category = category;
    }

    /** Takes items out of stock. The product guards its own invariant: stock never goes negative. */
    public void decreaseStock(int qty) {
        if (qty <= 0) {
            throw new BusinessRuleException("Quantity must be positive, got " + qty);
        }
        if (qty > stockQuantity) {
            throw new BusinessRuleException(String.format(
                    "Not enough stock for '%s': requested %d, available %d", name, qty, stockQuantity));
        }
        stockQuantity -= qty;
    }

    /** Puts items back into stock (used when an order is cancelled). */
    public void increaseStock(int qty) {
        if (qty <= 0) {
            throw new BusinessRuleException("Quantity must be positive, got " + qty);
        }
        stockQuantity += qty;
    }

    public boolean hasStock(int qty) {
        return qty <= stockQuantity;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public void setStockQuantity(int stockQuantity) {
        this.stockQuantity = stockQuantity;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public Long getVersion() {
        return version;
    }
}
