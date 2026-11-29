package com.shoplite.service;

import com.shoplite.dto.PageResponse;
import com.shoplite.dto.ProductRequest;
import com.shoplite.dto.ProductResponse;
import com.shoplite.entity.Category;
import com.shoplite.entity.Product;
import com.shoplite.exception.BadRequestException;
import com.shoplite.exception.BusinessRuleException;
import com.shoplite.exception.ResourceNotFoundException;
import com.shoplite.repository.CartItemRepository;
import com.shoplite.repository.CategoryRepository;
import com.shoplite.repository.OrderItemRepository;
import com.shoplite.repository.ProductRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static com.shoplite.repository.ProductSpecifications.hasCategory;
import static com.shoplite.repository.ProductSpecifications.nameContains;
import static com.shoplite.repository.ProductSpecifications.priceAtLeast;
import static com.shoplite.repository.ProductSpecifications.priceAtMost;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartItemRepository cartItemRepository;

    public ProductService(ProductRepository productRepository,
                          CategoryRepository categoryRepository,
                          OrderItemRepository orderItemRepository,
                          CartItemRepository cartItemRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.orderItemRepository = orderItemRepository;
        this.cartItemRepository = cartItemRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(String name, Long categoryId,
                                                BigDecimal minPrice, BigDecimal maxPrice,
                                                Pageable pageable) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BadRequestException(
                    "minPrice (" + minPrice + ") must not be greater than maxPrice (" + maxPrice + ")");
        }
        Specification<Product> spec = Specification.allOf(
                nameContains(name), hasCategory(categoryId), priceAtLeast(minPrice), priceAtMost(maxPrice));
        return PageResponse.from(productRepository.findAll(spec, pageable), this::toResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        return toResponse(findProduct(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        Category category = findCategory(request.categoryId());
        Product product = new Product(
                request.name().trim(), request.description(), request.price(), request.stockQuantity(), category);
        return toResponse(productRepository.save(product));
    }

    /** Full update (PUT): every field is replaced. Old orders keep their own unitPrice, so a new price never changes them. */
    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = findProduct(id);
        Category category = findCategory(request.categoryId());
        product.setName(request.name().trim());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setStockQuantity(request.stockQuantity());
        product.setCategory(category);
        return toResponse(product);
    }

    /**
     * Safe delete: a product that appears in any order is history and stays.
     * Otherwise remove it from every cart first, then delete it, all in one transaction.
     */
    @Transactional
    public void delete(Long id) {
        Product product = findProduct(id);
        if (orderItemRepository.existsByProductId(id)) {
            throw new BusinessRuleException(String.format(
                    "Product '%s' (id %d) appears in orders; set its stock to 0 instead", product.getName(), id));
        }
        cartItemRepository.deleteByProductId(id);
        productRepository.deleteById(id);
    }

    private Product findProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product " + id + " not found"));
    }

    private Category findCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category " + categoryId + " not found"));
    }

    private ProductResponse toResponse(Product product) {
        Category category = product.getCategory();
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getStockQuantity(),
                category.getId(),
                category.getName());
    }
}
