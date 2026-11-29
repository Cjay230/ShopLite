package com.shoplite.dto;

import java.math.BigDecimal;
import java.util.List;

public record CartResponse(Long customerId, List<CartLineResponse> items, BigDecimal total) {
}
