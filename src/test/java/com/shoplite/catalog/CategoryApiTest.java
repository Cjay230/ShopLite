package com.shoplite.catalog;

import com.shoplite.AbstractIntegrationTest;
import com.shoplite.dto.CategoryRequest;
import com.shoplite.entity.Category;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CategoryApiTest extends AbstractIntegrationTest {

    @Test
    void createCategory_returns201_withLocation_andTrimmedName() throws Exception {
        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new CategoryRequest("  Toys  "))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/categories/" + categoryRepository.findAll().get(0).getId())))
                .andExpect(jsonPath("$.name").value("Toys"));
    }

    @Test
    void createCategory_blankName_returns400() throws Exception {
        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new CategoryRequest("   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("name")));
    }

    @Test
    void createCategory_duplicateNameIgnoringCase_returns409() throws Exception {
        categoryRepository.save(new Category("Books"));

        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new CategoryRequest("bOoKs"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Category 'bOoKs' already exists"));
    }

    @Test
    void listCategories_returnsAll() throws Exception {
        createCategory();
        createCategory();

        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void renameCategory_returns200() throws Exception {
        Category category = createCategory();

        mockMvc.perform(put("/api/categories/{id}", category.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new CategoryRequest("Renamed"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed"));
    }

    @Test
    void renameCategory_toNameOfAnother_returns409() throws Exception {
        categoryRepository.save(new Category("Books"));
        Category other = categoryRepository.save(new Category("Games"));

        mockMvc.perform(put("/api/categories/{id}", other.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new CategoryRequest("books"))))
                .andExpect(status().isConflict());
    }

    @Test
    void renameCategory_unknownId_returns404() throws Exception {
        mockMvc.perform(put("/api/categories/{id}", 999_999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new CategoryRequest("Whatever"))))
                .andExpect(status().isNotFound());
    }

    // Rule 7: safe deletes

    @Test
    void deleteCategory_withProducts_returns409() throws Exception {
        Category category = createCategory();
        createProduct(category, "10.00", 5);

        mockMvc.perform(delete("/api/categories/{id}", category.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("still has products")));

        assertThat(categoryRepository.existsById(category.getId())).isTrue();
    }

    @Test
    void deleteCategory_empty_returns204() throws Exception {
        Category category = createCategory();

        mockMvc.perform(delete("/api/categories/{id}", category.getId()))
                .andExpect(status().isNoContent());

        assertThat(categoryRepository.existsById(category.getId())).isFalse();
    }

    @Test
    void deleteCategory_unknownId_returns404() throws Exception {
        mockMvc.perform(delete("/api/categories/{id}", 999_999))
                .andExpect(status().isNotFound());
    }
}
