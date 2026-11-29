package com.shoplite.dto;

import com.shoplite.entity.Order;
import com.shoplite.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Static factory shared by CheckoutService and OrderService, so both map an order the same way.
 * Must be called inside a transaction (the order's items are loaded lazily).
 */
public record OrderResponse(Long id, Long customerId, OrderStatus status, LocalDateTime createdAt,
                            BigDecimal total, List<OrderLineResponse> items) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(order.getId(), order.getCustomer().getId(), order.getStatus(),
                order.getCreatedAt(), order.getTotal(),
                order.getItems().stream().map(OrderLineResponse::from).toList());
    }
}
