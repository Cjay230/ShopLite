package com.shoplite.service;

import com.shoplite.dto.CategoryRequest;
import com.shoplite.dto.CategoryResponse;
import com.shoplite.entity.Category;
import com.shoplite.exception.BusinessRuleException;
import com.shoplite.exception.ResourceNotFoundException;
import com.shoplite.repository.CategoryRepository;
import com.shoplite.repository.ProductRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    /** Constructor injection: dependencies are final, explicit, and easy to replace in tests. */
    public CategoryService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> findAll() {
        return categoryRepository.findAll(Sort.by("id")).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new BusinessRuleException("Category '" + name + "' already exists");
        }
        return toResponse(categoryRepository.save(new Category(name)));
    }

    @Transactional
    public CategoryResponse rename(Long id, CategoryRequest request) {
        Category category = findCategory(id);
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new BusinessRuleException("Category '" + name + "' already exists");
        }
        category.setName(name);
        return toResponse(category);
    }

    /** Safe delete: a category that still has products cannot be removed. */
    @Transactional
    public void delete(Long id) {
        Category category = findCategory(id);
        if (productRepository.existsByCategoryId(id)) {
            throw new BusinessRuleException(String.format(
                    "Category '%s' (id %d) still has products; move or delete them first", category.getName(), id));
        }
        categoryRepository.delete(category);
    }

    private Category findCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category " + id + " not found"));
    }

    private CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName());
    }
}
