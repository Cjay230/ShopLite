package com.shoplite.service;

import com.shoplite.dto.CustomerRequest;
import com.shoplite.dto.CustomerResponse;
import com.shoplite.entity.Cart;
import com.shoplite.entity.Customer;
import com.shoplite.exception.BusinessRuleException;
import com.shoplite.exception.ResourceNotFoundException;
import com.shoplite.repository.CartRepository;
import com.shoplite.repository.CustomerRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final CartRepository cartRepository;

    public CustomerService(CustomerRepository customerRepository, CartRepository cartRepository) {
        this.customerRepository = customerRepository;
        this.cartRepository = cartRepository;
    }

    /**
     * Registers a customer and gives them an empty cart in the same transaction:
     * either both rows exist afterwards or neither does.
     */
    @Transactional
    public CustomerResponse register(CustomerRequest request) {
        String fullName = request.fullName().trim();
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (customerRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessRuleException("A customer with email '" + email + "' already exists");
        }
        Customer customer = customerRepository.save(new Customer(fullName, email));
        cartRepository.save(new Cart(customer));
        return toResponse(customer);
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> findAll() {
        return customerRepository.findAll(Sort.by("id")).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerResponse findById(Long id) {
        return customerRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Customer " + id + " not found"));
    }

    private CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(customer.getId(), customer.getFullName(), customer.getEmail());
    }
}
