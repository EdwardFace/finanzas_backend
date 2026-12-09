package com.edward.finanzas_backend.service;

import com.edward.finanzas_backend.dto.request.CreateCategoryRequest;
import com.edward.finanzas_backend.dto.request.UpdateCategoryRequest;
import com.edward.finanzas_backend.exception.CannotModifySystemCategoryException;
import com.edward.finanzas_backend.exception.CategoryInUseException;
import com.edward.finanzas_backend.exception.CategoryTypeLockedException;
import com.edward.finanzas_backend.exception.DuplicateCategoryException;
import com.edward.finanzas_backend.exception.InvalidCategoryTypeException;
import com.edward.finanzas_backend.exception.ResourceNotFoundException;
import com.edward.finanzas_backend.model.Category;
import com.edward.finanzas_backend.model.enums.TransactionType;
import com.edward.finanzas_backend.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public List<Category> listByUser(UUID userId, TransactionType type) {
        List<Category> merged = new ArrayList<>();

        if (type == null) {
            merged.addAll(categoryRepository.findByUserId(userId));
            merged.addAll(categoryRepository.findByUserIdIsNullAndIsDefaultTrue());
        } else {
            merged.addAll(categoryRepository.findByUserIdAndType(userId, type));
            merged.addAll(categoryRepository.findByUserIdIsNullAndIsDefaultTrueAndType(type));
        }

        return merged.stream()
                .sorted(Comparator
                        .comparing(Category::isDefault).reversed()
                        .thenComparing(Category::getName))
                .toList();
    }

    public Category getById(UUID id, UUID userId) {
        return categoryRepository.findByIdAndUserId(id, userId)
                .or(() -> categoryRepository.findByIdAndIsDefaultTrue(id))
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));
    }

    public Category create(CreateCategoryRequest request, UUID userId) {
        if (categoryRepository.existsByNameIgnoreCaseAndTypeAndUserId(
                request.name(), request.type(), userId)) {
            throw new DuplicateCategoryException(
                    "A category with name '" + request.name() + "' and type " + request.type()
                    + " already exists for this user.");
        }

        Category category = new Category();
        category.setUserId(userId);
        category.setName(request.name());
        category.setType(request.type());
        category.setDefault(false);
        return categoryRepository.save(category);
    }

    public Category update(UUID id, UpdateCategoryRequest request, UUID userId) {
        Category category = categoryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));

        if (category.isDefault()) {
            throw new CannotModifySystemCategoryException(
                    "System default categories cannot be modified.");
        }

        if (request.type() != category.getType() && categoryRepository.hasTransactions(id)) {
            throw new CategoryTypeLockedException(
                    "Cannot change the type of a category that has associated transactions.");
        }

        if (!request.name().equalsIgnoreCase(category.getName())
                || request.type() != category.getType()) {
            if (categoryRepository.existsByNameIgnoreCaseAndTypeAndUserId(
                    request.name(), request.type(), userId)) {
                throw new DuplicateCategoryException(
                        "A category with name '" + request.name() + "' and type " + request.type()
                        + " already exists for this user.");
            }
        }

        category.setName(request.name());
        category.setType(request.type());
        return categoryRepository.save(category);
    }

    public void delete(UUID id, UUID userId) {
        Category category = categoryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));

        if (category.isDefault()) {
            throw new CannotModifySystemCategoryException(
                    "System default categories cannot be deleted.");
        }

        if (categoryRepository.hasTransactions(id) || categoryRepository.hasBudgets(id)) {
            throw new CategoryInUseException(
                    "Cannot delete a category that has associated transactions or budgets.");
        }

        categoryRepository.delete(category);
    }

    // ── Used by TransactionService and TransactionMapper ──

    public void validateCategory(UUID categoryId, UUID userId, TransactionType transactionType) {
        Category category = categoryRepository.findByIdAndUserId(categoryId, userId)
                .or(() -> categoryRepository.findByIdAndIsDefaultTrue(categoryId))
                .orElseThrow(() -> new ResourceNotFoundException("Category", categoryId));

        if (category.getType() != transactionType) {
            throw new InvalidCategoryTypeException(
                    "Category '" + category.getName() + "' is of type " + category.getType()
                    + " but transaction type is " + transactionType
            );
        }
    }

    public String getCategoryName(UUID categoryId) {
        return categoryRepository.findById(categoryId)
                .map(Category::getName)
                .orElseThrow(() -> new ResourceNotFoundException("Category", categoryId));
    }

    public Map<UUID, Category> getByIds(Collection<UUID> ids) {
        return categoryRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));
    }
}
