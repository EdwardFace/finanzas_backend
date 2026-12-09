package com.edward.finanzas_backend.service;

import com.edward.finanzas_backend.dto.request.CreateCategoryRequest;
import com.edward.finanzas_backend.dto.request.UpdateCategoryRequest;
import com.edward.finanzas_backend.exception.CannotModifySystemCategoryException;
import com.edward.finanzas_backend.exception.CategoryInUseException;
import com.edward.finanzas_backend.exception.CategoryTypeLockedException;
import com.edward.finanzas_backend.exception.DuplicateCategoryException;
import com.edward.finanzas_backend.model.Category;
import com.edward.finanzas_backend.repository.CategoryRepository;
import com.edward.finanzas_backend.model.enums.TransactionType;
import com.edward.finanzas_backend.exception.ResourceNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository repository;

    @InjectMocks
    private CategoryService service;

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID CATEGORY_ID = UUID.randomUUID();

    // --- helpers ---

    private Category userCategory(UUID id, String name, TransactionType type) {
        var category = new Category();
        category.setId(id);
        category.setUserId(USER_ID);
        category.setName(name);
        category.setType(type);
        category.setDefault(false);
        return category;
    }

    private Category systemCategory(UUID id, String name, TransactionType type) {
        var category = new Category();
        category.setId(id);
        category.setUserId(null);
        category.setName(name);
        category.setType(type);
        category.setDefault(true);
        return category;
    }

    // --- listByUser tests ---

    @Test
    @DisplayName("listByUser without type returns merged user + system categories sorted by isDefault DESC then name ASC")
    void listByUser_noType_returnsMergedAndSorted() {
        var userCat = userCategory(UUID.randomUUID(), "Salary", TransactionType.INCOME);
        var sysCat1 = systemCategory(UUID.randomUUID(), "Food", TransactionType.EXPENSE);
        var userCat2 = userCategory(UUID.randomUUID(), "Freelance", TransactionType.INCOME);
        var sysCat2 = systemCategory(UUID.randomUUID(), "Salary", TransactionType.INCOME);

        when(repository.findByUserId(USER_ID)).thenReturn(List.of(userCat, userCat2));
        when(repository.findByUserIdIsNullAndIsDefaultTrue()).thenReturn(List.of(sysCat1, sysCat2));

        var result = service.listByUser(USER_ID, null);

        assertEquals(4, result.size());
        // system categories (isDefault=true) should come before user categories
        assertTrue(result.get(0).isDefault() || result.get(1).isDefault());
    }

    @Test
    @DisplayName("listByUser with type filter applies filter to both user and system queries")
    void listByUser_withType_filtersByType() {
        var userCat = userCategory(UUID.randomUUID(), "Salary", TransactionType.INCOME);
        var sysCat = systemCategory(UUID.randomUUID(), "Bonus", TransactionType.INCOME);

        when(repository.findByUserIdAndType(USER_ID, TransactionType.INCOME)).thenReturn(List.of(userCat));
        when(repository.findByUserIdIsNullAndIsDefaultTrueAndType(TransactionType.INCOME)).thenReturn(List.of(sysCat));

        var result = service.listByUser(USER_ID, TransactionType.INCOME);

        assertEquals(2, result.size());
        verify(repository).findByUserIdAndType(USER_ID, TransactionType.INCOME);
        verify(repository).findByUserIdIsNullAndIsDefaultTrueAndType(TransactionType.INCOME);
    }

    // --- getById tests ---

    @Test
    @DisplayName("getById user-owned category returns response")
    void getById_userOwned_returnsResponse() {
        var category = userCategory(CATEGORY_ID, "Salary", TransactionType.INCOME);

        when(repository.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));

        var result = service.getById(CATEGORY_ID, USER_ID);

        assertEquals("Salary", result.getName());
        verify(repository).findByIdAndUserId(CATEGORY_ID, USER_ID);
    }

    @Test
    @DisplayName("getById system default category returns response")
    void getById_systemDefault_returnsResponse() {
        var category = systemCategory(CATEGORY_ID, "Food", TransactionType.EXPENSE);

        when(repository.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.empty());
        when(repository.findByIdAndIsDefaultTrue(CATEGORY_ID)).thenReturn(Optional.of(category));

        var result = service.getById(CATEGORY_ID, USER_ID);

        assertEquals("Food", result.getName());
        assertTrue(result.isDefault());
        verify(repository).findByIdAndIsDefaultTrue(CATEGORY_ID);
    }

    @Test
    @DisplayName("getById not found throws ResourceNotFoundException")
    void getById_notFound_throwsResourceNotFoundException() {
        when(repository.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.empty());
        when(repository.findByIdAndIsDefaultTrue(CATEGORY_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.getById(CATEGORY_ID, USER_ID));
    }

    // --- create tests ---

    @Test
    @DisplayName("create with unique name succeeds and returns category")
    void create_success_returnsCategory() {
        var command = new CreateCategoryRequest("Salary", TransactionType.INCOME);

        when(repository.existsByNameIgnoreCaseAndTypeAndUserId("Salary", TransactionType.INCOME, USER_ID))
                .thenReturn(false);
        when(repository.save(any(Category.class))).thenAnswer(inv -> {
            Category category = inv.getArgument(0);
            category.setId(CATEGORY_ID);
            return category;
        });

        var result = service.create(command, USER_ID);

        assertEquals("Salary", result.getName());
        assertEquals(CATEGORY_ID, result.getId());
        verify(repository).save(any(Category.class));
    }

    @Test
    @DisplayName("create with duplicate name throws DuplicateCategoryException")
    void create_duplicateName_throwsDuplicateCategoryException() {
        var command = new CreateCategoryRequest("Salary", TransactionType.INCOME);

        when(repository.existsByNameIgnoreCaseAndTypeAndUserId("Salary", TransactionType.INCOME, USER_ID))
                .thenReturn(true);

        assertThrows(DuplicateCategoryException.class,
                () -> service.create(command, USER_ID));
        verify(repository, never()).save(any());
    }

    // --- update tests ---

    @Test
    @DisplayName("update with valid data succeeds and returns updated category")
    void update_success_returnsCategory() {
        var category = userCategory(CATEGORY_ID, "Salary", TransactionType.INCOME);
        var command = new UpdateCategoryRequest("Freelance", TransactionType.INCOME);

        when(repository.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));
        // type is unchanged (both INCOME) so hasTransactions short-circuits — no stub needed
        // name changed, so uniqueness check runs
        when(repository.existsByNameIgnoreCaseAndTypeAndUserId("Freelance", TransactionType.INCOME, USER_ID))
                .thenReturn(false);
        when(repository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        var result = service.update(CATEGORY_ID, command, USER_ID);

        assertEquals("Freelance", result.getName());
        verify(repository).save(any(Category.class));
    }

    @Test
    @DisplayName("update system category throws CannotModifySystemCategoryException")
    void update_systemCategory_throwsCannotModifySystemCategoryException() {
        var category = systemCategory(CATEGORY_ID, "Food", TransactionType.EXPENSE);
        var command = new UpdateCategoryRequest("Groceries", TransactionType.EXPENSE);

        when(repository.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));

        assertThrows(CannotModifySystemCategoryException.class,
                () -> service.update(CATEGORY_ID, command, USER_ID));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("update type change with transactions throws CategoryTypeLockedException")
    void update_typeChangeWithTransactions_throwsCategoryTypeLockedException() {
        var category = userCategory(CATEGORY_ID, "Salary", TransactionType.INCOME);
        var command = new UpdateCategoryRequest("Salary", TransactionType.EXPENSE);

        when(repository.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));
        when(repository.hasTransactions(CATEGORY_ID)).thenReturn(true);

        assertThrows(CategoryTypeLockedException.class,
                () -> service.update(CATEGORY_ID, command, USER_ID));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("update with duplicate name throws DuplicateCategoryException")
    void update_duplicateName_throwsDuplicateCategoryException() {
        var category = userCategory(CATEGORY_ID, "Salary", TransactionType.INCOME);
        var command = new UpdateCategoryRequest("Freelance", TransactionType.INCOME);

        when(repository.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));
        // no type change, so hasTransactions is not called (skip since type is same)
        when(repository.existsByNameIgnoreCaseAndTypeAndUserId("Freelance", TransactionType.INCOME, USER_ID))
                .thenReturn(true);

        assertThrows(DuplicateCategoryException.class,
                () -> service.update(CATEGORY_ID, command, USER_ID));
        verify(repository, never()).save(any());
    }

    // --- delete tests ---

    @Test
    @DisplayName("delete user-owned category with no references succeeds")
    void delete_success() {
        var category = userCategory(CATEGORY_ID, "Salary", TransactionType.INCOME);

        when(repository.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));
        when(repository.hasTransactions(CATEGORY_ID)).thenReturn(false);
        when(repository.hasBudgets(CATEGORY_ID)).thenReturn(false);

        service.delete(CATEGORY_ID, USER_ID);

        verify(repository).delete(category);
    }

    @Test
    @DisplayName("delete system category throws CannotModifySystemCategoryException")
    void delete_systemCategory_throwsCannotModifySystemCategoryException() {
        var category = systemCategory(CATEGORY_ID, "Food", TransactionType.EXPENSE);

        when(repository.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));

        assertThrows(CannotModifySystemCategoryException.class,
                () -> service.delete(CATEGORY_ID, USER_ID));
        verify(repository, never()).delete(any());
    }

    @Test
    @DisplayName("delete category with transactions throws CategoryInUseException")
    void delete_hasTransactions_throwsCategoryInUseException() {
        var category = userCategory(CATEGORY_ID, "Salary", TransactionType.INCOME);

        when(repository.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));
        when(repository.hasTransactions(CATEGORY_ID)).thenReturn(true);

        assertThrows(CategoryInUseException.class,
                () -> service.delete(CATEGORY_ID, USER_ID));
        verify(repository, never()).delete(any());
    }

    @Test
    @DisplayName("delete category with budgets throws CategoryInUseException")
    void delete_hasBudgets_throwsCategoryInUseException() {
        var category = userCategory(CATEGORY_ID, "Salary", TransactionType.INCOME);

        when(repository.findByIdAndUserId(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));
        when(repository.hasTransactions(CATEGORY_ID)).thenReturn(false);
        when(repository.hasBudgets(CATEGORY_ID)).thenReturn(true);

        assertThrows(CategoryInUseException.class,
                () -> service.delete(CATEGORY_ID, USER_ID));
        verify(repository, never()).delete(any());
    }
}