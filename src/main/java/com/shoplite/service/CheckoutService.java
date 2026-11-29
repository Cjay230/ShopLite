package com.shoplite.service;

import com.shoplite.dto.OrderResponse;
import com.shoplite.entity.Cart;
import com.shoplite.entity.CartItem;
import com.shoplite.entity.Order;
import com.shoplite.entity.OrderItem;
import com.shoplite.entity.Product;
import com.shoplite.exception.BusinessRuleException;
import com.shoplite.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Turns a cart into an order, all or nothing. Everything runs in one transaction:
 * if anything throws, stock, order and cart all roll back together.
 */
@Service
public class CheckoutService {

    private final CartService cartService;
    private final OrderRepository orderRepository;

    public CheckoutService(CartService cartService, OrderRepository orderRepository) {
        this.cartService = cartService;
        this.orderRepository = orderRepository;
    }

    @Transactional
    public OrderResponse checkout(Long customerId) {
        // 1. Load the cart (404 if the customer does not exist).
        Cart cart = cartService.loadCart(customerId);
        if (cart.isEmpty()) {
            throw new BusinessRuleException("Cart is empty");
        }

        // 2. Check every line before touching anything, and report every shortage at once.
        List<CartItem> lines = cart.getItems();
        List<String> shortages = lines.stream()
                .filter(line -> !line.getProduct().hasStock(line.getQuantity()))
                .map(line -> String.format("'%s' (requested %d, available %d)",
                        line.getProduct().getName(), line.getQuantity(), line.getProduct().getStockQuantity()))
                .toList();
        if (!shortages.isEmpty()) {
            throw new BusinessRuleException("Not enough stock for " + String.join(", ", shortages));
        }

        // 3-4. Take the stock and copy each line into the order at today's price.
        Order order = new Order(cart.getCustomer());
        for (CartItem line : lines) {
            Product product = line.getProduct();
            product.decreaseStock(line.getQuantity());
            order.addItem(new OrderItem(order, product, line.getQuantity(), product.getPrice()));
        }

        // 5. Total from the copied prices, then save (cascade saves the items).
        order.calculateTotal();
        Order saved = orderRepository.save(order);

        // 6. Empty the cart; orphanRemoval deletes the cart lines when the transaction commits.
        cart.clear();
        return OrderResponse.from(saved);
    }
}
