package com.shoplite.dto;

import java.math.BigDecimal;

public record CartLineResponse(Long productId, String productName, BigDecimal unitPrice, int quantity, BigDecimal subtotal) {
}
