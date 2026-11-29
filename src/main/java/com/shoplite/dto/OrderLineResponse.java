package com.shoplite.dto;

import com.shoplite.entity.OrderItem;

import java.math.BigDecimal;

public record OrderLineResponse(Long productId, String productName, BigDecimal unitPrice, int quantity, BigDecimal subtotal) {
    public static OrderLineResponse from(OrderItem item) {
        return new OrderLineResponse(item.getProduct().getId(), item.getProduct().getName(),
                item.getUnitPrice(), item.getQuantity(), item.getSubtotal());
    }
}
