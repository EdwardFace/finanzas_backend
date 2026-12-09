package com.edward.finanzas_backend.service;

import com.edward.finanzas_backend.dto.request.BudgetFilterRequest;
import com.edward.finanzas_backend.dto.request.CreateBudgetRequest;
import com.edward.finanzas_backend.dto.request.UpdateBudgetRequest;
import com.edward.finanzas_backend.dto.response.BudgetListResponse;
import com.edward.finanzas_backend.dto.response.BudgetResponse;
import com.edward.finanzas_backend.exception.DuplicateBudgetException;
import com.edward.finanzas_backend.exception.ResourceNotFoundException;
import com.edward.finanzas_backend.mapper.BudgetMapper;
import com.edward.finanzas_backend.model.Budget;
import com.edward.finanzas_backend.model.Category;
import com.edward.finanzas_backend.model.enums.TransactionType;
import com.edward.finanzas_backend.repository.BudgetRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final CategoryService categoryService;
    private final BudgetMapper budgetMapper;
    private final TransactionService transactionService;
    private final UserService userService;
    private final Clock clock;

    public BudgetService(BudgetRepository budgetRepository,
                         CategoryService categoryService,
                         BudgetMapper budgetMapper,
                         TransactionService transactionService,
                         UserService userService,
                         Clock clock) {
        this.budgetRepository = budgetRepository;
        this.categoryService = categoryService;
        this.budgetMapper = budgetMapper;
        this.transactionService = transactionService;
        this.userService = userService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public BudgetListResponse list(UUID userId, BudgetFilterRequest filter) {
        int month;
        int year;
        if (filter.month() == null || filter.year() == null) {
            ZoneId zone = userService.resolveZoneId(userId);
            LocalDate today = LocalDate.now(clock.withZone(zone));
            month = filter.month() != null ? filter.month() : today.getMonthValue();
            year = filter.year() != null ? filter.year() : today.getYear();
        } else {
            month = filter.month();
            year = filter.year();
        }

        List<Budget> budgets = budgetRepository.findByUserIdAndMonthAndYear(userId, month, year);
        List<BudgetResponse> items = assemble(userId, budgets, month, year).stream()
                .filter(item -> filter.status() == null || item.status() == filter.status())
                .sorted(Comparator.comparing(BudgetResponse::categoryName, String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new BudgetListResponse(items);
    }

    public BudgetResponse create(UUID userId, CreateBudgetRequest request) {
        categoryService.validateCategory(request.categoryId(), userId, TransactionType.EXPENSE);

        if (budgetRepository.existsByUserIdAndCategoryIdAndMonthAndYear(
                userId, request.categoryId(), request.month(), request.year())) {
            throw duplicate(request);
        }

        Budget budget = new Budget();
        budget.setUserId(userId);
        budget.setCategoryId(request.categoryId());
        budget.setAmount(request.amount());
        budget.setMonth(request.month());
        budget.setYear(request.year());
        budget.setAlertPercent(request.alertPercent());

        Budget saved;
        try {
            saved = budgetRepository.saveAndFlush(budget);
        } catch (DataIntegrityViolationException ex) {
            throw duplicate(request);
        }

        return assemble(userId, List.of(saved), saved.getMonth(), saved.getYear()).get(0);
    }

    public BudgetResponse update(UUID userId, UUID id, UpdateBudgetRequest request) {
        Budget budget = budgetRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Budget", id));

        if (request.amount() != null) {
            budget.setAmount(request.amount());
        }
        if (request.alertPercent() != null) {
            budget.setAlertPercent(request.alertPercent());
        }

        Budget saved = budgetRepository.saveAndFlush(budget);
        return assemble(userId, List.of(saved), saved.getMonth(), saved.getYear()).get(0);
    }

    public void delete(UUID userId, UUID id) {
        Budget budget = budgetRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Budget", id));
        budgetRepository.delete(budget);
    }

    /**
     * Builds responses for budgets that share the same period using one spend
     * query and one category lookup, regardless of how many budgets there are.
     */
    private List<BudgetResponse> assemble(UUID userId, List<Budget> budgets, int month, int year) {
        if (budgets.isEmpty()) {
            return List.of();
        }
        Set<UUID> categoryIds = budgets.stream().map(Budget::getCategoryId).collect(Collectors.toSet());
        Map<UUID, BigDecimal> spentByCategory =
                transactionService.sumNetExpensesByCategory(userId, categoryIds, month, year);
        Map<UUID, Category> categories = categoryService.getByIds(categoryIds);

        return budgets.stream()
                .map(budget -> budgetMapper.toResponse(
                        budget,
                        categories.get(budget.getCategoryId()),
                        spentByCategory.getOrDefault(budget.getCategoryId(), BigDecimal.ZERO)))
                .toList();
    }

    private DuplicateBudgetException duplicate(CreateBudgetRequest request) {
        return new DuplicateBudgetException(
                "A budget already exists for this category in " + request.month() + "/" + request.year() + ".");
    }
}
