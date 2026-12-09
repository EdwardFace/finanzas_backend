package com.edward.finanzas_backend.controller;

import com.edward.finanzas_backend.dto.request.CreateCategoryRequest;
import com.edward.finanzas_backend.dto.request.UpdateCategoryRequest;
import com.edward.finanzas_backend.dto.response.CategoryResponse;
import com.edward.finanzas_backend.mapper.CategoryMapper;
import com.edward.finanzas_backend.model.enums.TransactionType;
import com.edward.finanzas_backend.service.CategoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/categories")
public class CategoryController {

    private final CategoryService categoryService;
    private final CategoryMapper categoryMapper;

    public CategoryController(CategoryService categoryService, CategoryMapper categoryMapper) {
        this.categoryService = categoryService;
        this.categoryMapper = categoryMapper;
    }

    @GetMapping
    public ResponseEntity<List<CategoryResponse>> listCategories(
            @RequestParam(required = false) TransactionType type) {
        UUID userId = getCurrentUserId();
        return ResponseEntity.ok(categoryService.listByUser(userId, type)
                .stream().map(categoryMapper::toResponse).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CategoryResponse> getCategory(@PathVariable UUID id) {
        UUID userId = getCurrentUserId();
        return ResponseEntity.ok(categoryMapper.toResponse(categoryService.getById(id, userId)));
    }

    @PostMapping
    public ResponseEntity<CategoryResponse> createCategory(
            @Valid @RequestBody CreateCategoryRequest request) {
        UUID userId = getCurrentUserId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(categoryMapper.toResponse(categoryService.create(request, userId)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CategoryResponse> updateCategory(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateCategoryRequest request) {
        UUID userId = getCurrentUserId();
        return ResponseEntity.ok(categoryMapper.toResponse(categoryService.update(id, request, userId)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCategory(@PathVariable UUID id) {
        UUID userId = getCurrentUserId();
        categoryService.delete(id, userId);
        return ResponseEntity.noContent().build();
    }

    private UUID getCurrentUserId() {
        return UUID.fromString(SecurityContextHolder.getContext().getAuthentication().getName());
    }
}
