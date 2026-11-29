package com.shoplite.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Body of PUT /api/customers/{id}/cart/items/{productId}. To remove a line, use DELETE. */
public record UpdateCartItemRequest(@NotNull @Positive Integer quantity) {
}
