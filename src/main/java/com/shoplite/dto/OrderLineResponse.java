package com.shoplite.dto;

import com.shoplite.entity.OrderItem;

import java.math.BigDecimal;

/** unitPrice is the price paid at checkout, not the product's current price. */
public record OrderLineResponse(Long productId, String productName, BigDecimal unitPrice, int quantity, BigDecimal subtotal) {

    public static OrderLineResponse from(OrderItem item) {
        return new OrderLineResponse(item.getProduct().getId(), item.getProduct().getName(),
                item.getUnitPrice(), item.getQuantity(), item.getSubtotal());
    }
}
