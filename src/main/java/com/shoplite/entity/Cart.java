package com.shoplite.entity;

import com.shoplite.exception.BusinessRuleException;
import com.shoplite.exception.ResourceNotFoundException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * A customer's cart. All changes to its lines go through the methods below, so the
 * rules (merge duplicate products, never more than the stock) live in one place.
 */
@Entity
@Table(name = "cart")
public class Cart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "customer_id", nullable = false, unique = true)
    private Customer customer;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CartItem> items = new ArrayList<>();

    protected Cart() {
        // for JPA
    }

    public Cart(Customer customer) {
        this.customer = customer;
    }

    /**
     * Adds a product. If it is already in the cart the existing line grows (merge).
     * The resulting quantity may not exceed the product's stock.
     */
    public void addItem(Product product, int quantity) {
        Optional<CartItem> existing = findItem(product.getId());
        int newQuantity = quantity + existing.map(CartItem::getQuantity).orElse(0);
        requireStock(product, newQuantity);
        if (existing.isPresent()) {
            existing.get().increaseQuantity(quantity);
        } else {
            items.add(new CartItem(this, product, quantity));
        }
    }

    /** Sets a line to an exact quantity. The product must already be in the cart. */
    public void updateQuantity(Long productId, int quantity) {
        CartItem item = requireItem(productId);
        requireStock(item.getProduct(), quantity);
        item.changeQuantity(quantity);
    }

    /** Removes a line; orphanRemoval deletes the row. */
    public void removeItem(Long productId) {
        items.remove(requireItem(productId));
    }

    public void clear() {
        items.clear();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    /** Sum of the line subtotals with BigDecimal.add: no floating-point rounding. */
    public BigDecimal getTotal() {
        return items.stream()
                .map(CartItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Optional<CartItem> findItem(Long productId) {
        return items.stream()
                .filter(item -> item.getProduct().getId().equals(productId))
                .findFirst();
    }

    private CartItem requireItem(Long productId) {
        return findItem(productId).orElseThrow(() -> new ResourceNotFoundException(
                "Product " + productId + " is not in the cart of customer " + customer.getId()));
    }

    private static void requireStock(Product product, int quantity) {
        if (!product.hasStock(quantity)) {
            throw new BusinessRuleException(String.format(
                    "Not enough stock for '%s': requested %d, available %d",
                    product.getName(), quantity, product.getStockQuantity()));
        }
    }

    public Long getId() {
        return id;
    }

    public Customer getCustomer() {
        return customer;
    }

    /** Read-only view: callers cannot bypass addItem/removeItem. */
    public List<CartItem> getItems() {
        return Collections.unmodifiableList(items);
    }
}
