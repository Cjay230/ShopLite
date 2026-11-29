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
        Cart cart = cartService.loadCart(customerId);
        if (cart.isEmpty()) {
            throw new BusinessRuleException("Cart is empty");
        }

        List<CartItem> lines = cart.getItems();
        List<String> shortages = lines.stream()
                .filter(line -> !line.getProduct().hasStock(line.getQuantity()))
                .map(line -> String.format("'%s' (requested %d, available %d)",
                        line.getProduct().getName(), line.getQuantity(), line.getProduct().getStockQuantity()))
                .toList();
        if (!shortages.isEmpty()) {
            throw new BusinessRuleException("Not enough stock for " + String.join(", ", shortages));
        }

        Order order = new Order(cart.getCustomer());
        for (CartItem line : lines) {
            Product product = line.getProduct();
            product.decreaseStock(line.getQuantity());
            order.addItem(new OrderItem(order, product, line.getQuantity(), product.getPrice()));
        }

        order.calculateTotal();
        Order saved = orderRepository.save(order);

        cart.clear();
        return OrderResponse.from(saved);
    }
}
