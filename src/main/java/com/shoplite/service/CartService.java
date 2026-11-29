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

/**
 * Loads the cart and product, then lets the Cart entity apply the rules (merge, stock check).
 * Every price, subtotal and total in the response is computed here on the server.
 */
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

    // Not readOnly: loadCart may create a missing cart.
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

    /**
     * Public so CheckoutService can reuse it. Missing customer means 404.
     * A customer created without a cart (e.g. by hand in the H2 console) gets one on first use.
     */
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
