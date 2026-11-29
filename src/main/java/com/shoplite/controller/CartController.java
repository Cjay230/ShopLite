package com.shoplite.controller;

import com.shoplite.dto.AddCartItemRequest;
import com.shoplite.dto.CartResponse;
import com.shoplite.dto.UpdateCartItemRequest;
import com.shoplite.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HTTP only: parse the request, call the service, choose the status code. */
@RestController
@RequestMapping("/api/customers/{customerId}/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public CartResponse get(@PathVariable Long customerId) {
        return cartService.getCart(customerId);
    }

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addItem(@PathVariable Long customerId,
                                                @Valid @RequestBody AddCartItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cartService.addItem(customerId, request));
    }

    @PutMapping("/items/{productId}")
    public CartResponse updateItem(@PathVariable Long customerId, @PathVariable Long productId,
                                   @Valid @RequestBody UpdateCartItemRequest request) {
        return cartService.updateItem(customerId, productId, request);
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<Void> removeItem(@PathVariable Long customerId, @PathVariable Long productId) {
        cartService.removeItem(customerId, productId);
        return ResponseEntity.noContent().build();
    }
}
