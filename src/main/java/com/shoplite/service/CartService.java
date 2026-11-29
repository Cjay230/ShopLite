package com.shoplite.service;

import com.shoplite.dto.AddCartItemRequest;
import com.shoplite.dto.CartLineResponse;
import com.shoplite.dto.CartResponse;
import com.shoplite.dto.UpdateCartItemRequest;
import com.shoplite.entity.Cart;
import com.shoplite.entity.CartItem;
import com.shoplite.entity.Product;
import com.shoplite.exception.ResourceNotFoundException;
import com.shoplite.repository.CartRepository;
import com.shoplite.repository.CustomerRepository;
import com.shoplite.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartService {
    private final CustomerRepository customerRepository;
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;

    public CartService(CustomerRepository customerRepository, CartRepository cartRepository,
                       ProductRepository productRepository) {
        this.customerRepository = customerRepository;
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    public CartResponse getCart(Long customerId) {
        return toResponse(loadCart(customerId));
    }

    @Transactional
    public CartResponse addItem(Long customerId, AddCartItemRequest request) {
        Cart cart = loadCart(customerId);
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product " + request.productId() + " not found"));
        cart.addItem(product, request.quantity());
        return toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartResponse updateItem(Long customerId, Long productId, UpdateCartItemRequest request) {
        Cart cart = loadCart(customerId);
        cart.updateQuantity(productId, request.quantity());
        return toResponse(cart);
    }

    @Transactional
    public void removeItem(Long customerId, Long productId) {
        loadCart(customerId).removeItem(productId);
    }

    @Transactional
    public Cart loadCart(Long customerId) {
        return cartRepository.findByCustomerId(customerId)
                .orElseGet(() -> cartRepository.save(new Cart(customerRepository.findById(customerId)
                        .orElseThrow(() -> new ResourceNotFoundException("Customer " + customerId + " not found")))));
    }

    private CartResponse toResponse(Cart cart) {
        return new CartResponse(
                cart.getCustomer().getId(),
                cart.getItems().stream().map(this::toLine).toList(),
                cart.getTotal());
    }

    private CartLineResponse toLine(CartItem item) {
        Product product = item.getProduct();
        return new CartLineResponse(product.getId(), product.getName(), product.getPrice(),
                item.getQuantity(), item.getSubtotal());
    }
}
