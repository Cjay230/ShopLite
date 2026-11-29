package com.shoplite.controller;

import com.shoplite.dto.OrderResponse;
import com.shoplite.service.OrderService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** HTTP only: parse the request, call the service, return the result. */
@RestController
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/api/customers/{customerId}/orders")
    public List<OrderResponse> listForCustomer(@PathVariable Long customerId) {
        return orderService.findByCustomer(customerId);
    }

    @GetMapping("/api/orders/{orderId}")
    public OrderResponse get(@PathVariable Long orderId) {
        return orderService.findById(orderId);
    }

    @PostMapping("/api/orders/{orderId}/ship")
    public OrderResponse ship(@PathVariable Long orderId) {
        return orderService.ship(orderId);
    }

    @PostMapping("/api/orders/{orderId}/cancel")
    public OrderResponse cancel(@PathVariable Long orderId) {
        return orderService.cancel(orderId);
    }
}
