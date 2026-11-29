package com.shoplite.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Body of POST /api/customers/{id}/cart/items. No price: the server always uses the database price. */
public record AddCartItemRequest(
        @NotNull Long productId,
        @NotNull @Positive Integer quantity) {
}
