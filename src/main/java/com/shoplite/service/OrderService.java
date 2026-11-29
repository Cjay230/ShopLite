package com.shoplite.service;

import com.shoplite.dto.OrderResponse;
import com.shoplite.entity.Order;
import com.shoplite.entity.OrderItem;
import com.shoplite.exception.ResourceNotFoundException;
import com.shoplite.repository.CustomerRepository;
import com.shoplite.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Reads orders and drives the workflow. The transition rules themselves live in Order / OrderStatus. */
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;

    public OrderService(OrderRepository orderRepository, CustomerRepository customerRepository) {
        this.orderRepository = orderRepository;
        this.customerRepository = customerRepository;
    }

    /** Newest first; an unknown customer is a 404, not an empty list. */
    @Transactional(readOnly = true)
    public List<OrderResponse> findByCustomer(Long customerId) {
        if (!customerRepository.existsById(customerId)) {
            throw new ResourceNotFoundException("Customer " + customerId + " not found");
        }
        return orderRepository.findByCustomerIdOrderByCreatedAtDescIdDesc(customerId).stream()
                .map(OrderResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse findById(Long orderId) {
        return OrderResponse.from(loadOrder(orderId));
    }

    @Transactional
    public OrderResponse ship(Long orderId) {
        Order order = loadOrder(orderId);
        order.ship();
        return OrderResponse.from(order);
    }

    /** Cancel and put every item back into stock, in one transaction. */
    @Transactional
    public OrderResponse cancel(Long orderId) {
        Order order = loadOrder(orderId);
        order.cancel();
        for (OrderItem item : order.getItems()) {
            item.getProduct().increaseStock(item.getQuantity());
        }
        return OrderResponse.from(order);
    }

    private Order loadOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order " + orderId + " not found"));
    }
}
