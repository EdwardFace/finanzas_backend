package com.edward.finanzas_backend.service;

import com.edward.finanzas_backend.dto.request.BudgetFilterRequest;
import com.edward.finanzas_backend.dto.request.CreateBudgetRequest;
import com.edward.finanzas_backend.dto.request.UpdateBudgetRequest;
import com.edward.finanzas_backend.dto.response.BudgetResponse;
import com.edward.finanzas_backend.exception.DuplicateBudgetException;
import com.edward.finanzas_backend.exception.ResourceNotFoundException;
import com.edward.finanzas_backend.mapper.BudgetMapper;
import com.edward.finanzas_backend.model.Budget;
import com.edward.finanzas_backend.model.Category;
import com.edward.finanzas_backend.model.enums.BudgetStatus;
import com.edward.finanzas_backend.model.enums.TransactionType;
import com.edward.finanzas_backend.repository.BudgetRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BudgetServiceTest {

    @Mock
    private BudgetRepository budgetRepository;

    @Mock
    private CategoryService categoryService;

    @Mock
    private BudgetMapper budgetMapper;

    @Mock
    private TransactionService transactionService;

    @Mock
    private UserService userService;

    @InjectMocks
    private BudgetService service;

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID CATEGORY_ID = UUID.randomUUID();

    private CreateBudgetRequest request(Integer alertPercent) {
        return new CreateBudgetRequest(CATEGORY_ID, new BigDecimal("100000"), 11, 2026, alertPercent);
    }

    @Test
    @DisplayName("create throws DUPLICATE_BUDGET when the pre-check finds an existing budget")
    void create_existingBudget_throwsDuplicate() {
        when(budgetRepository.existsByUserIdAndCategoryIdAndMonthAndYear(USER_ID, CATEGORY_ID, 11, 2026))
                .thenReturn(true);

        var ex = assertThrows(DuplicateBudgetException.class, () -> service.create(USER_ID, request(null)));

        assertEquals("DUPLICATE_BUDGET", ex.getErrorCode());
        verify(budgetRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("create maps a unique-constraint race to DUPLICATE_BUDGET")
    void create_constraintViolation_throwsDuplicate() {
        when(budgetRepository.existsByUserIdAndCategoryIdAndMonthAndYear(
                eq(USER_ID), eq(CATEGORY_ID), anyInt(), anyInt())).thenReturn(false);
        when(budgetRepository.saveAndFlush(any(Budget.class)))
                .thenThrow(new DataIntegrityViolationException("uq_budget_period"));

        var ex = assertThrows(DuplicateBudgetException.class, () -> service.create(USER_ID, request(50)));

        assertEquals("DUPLICATE_BUDGET", ex.getErrorCode());
    }

    @Test
    @DisplayName("request defaults alertPercent to 80 when omitted")
    void request_omittedAlertPercent_defaultsTo80() {
        assertEquals(80, request(null).alertPercent());
    }

    @Test
    @DisplayName("create persists a budget for the authenticated user with the default alertPercent")
    void create_valid_persistsWithDefaultAlertPercent() {
        Category category = new Category();
        category.setId(CATEGORY_ID);
        category.setType(TransactionType.EXPENSE);
        when(budgetRepository.existsByUserIdAndCategoryIdAndMonthAndYear(
                eq(USER_ID), eq(CATEGORY_ID), anyInt(), anyInt())).thenReturn(false);
        when(budgetRepository.saveAndFlush(any(Budget.class))).thenAnswer(inv -> inv.getArgument(0));
        when(categoryService.getByIds(any())).thenReturn(Map.of(CATEGORY_ID, category));

        service.create(USER_ID, request(null));

        ArgumentCaptor<Budget> captor = ArgumentCaptor.forClass(Budget.class);
        verify(budgetRepository).saveAndFlush(captor.capture());
        assertEquals(USER_ID, captor.getValue().getUserId());
        assertEquals(80, captor.getValue().getAlertPercent());
        verify(categoryService).validateCategory(CATEGORY_ID, USER_ID, TransactionType.EXPENSE);
    }

    // --- list ---

    private static final UUID CATEGORY_B = UUID.randomUUID();

    private BudgetService listService(Instant now) {
        return new BudgetService(budgetRepository, categoryService, new BudgetMapper(),
                transactionService, userService, Clock.fixed(now, ZoneOffset.UTC));
    }

    private Budget budget(UUID categoryId, String amount, int alertPercent, int month, int year) {
        Budget b = new Budget();
        b.setId(UUID.randomUUID());
        b.setUserId(USER_ID);
        b.setCategoryId(categoryId);
        b.setAmount(new BigDecimal(amount));
        b.setAlertPercent(alertPercent);
        b.setMonth(month);
        b.setYear(year);
        return b;
    }

    private Category category(UUID id, String name) {
        Category c = new Category();
        c.setId(id);
        c.setName(name);
        return c;
    }

    @Test
    @DisplayName("list defaults to the month in the user's zone, not in UTC")
    void list_defaultPeriod_usesUserZone() {
        // 2026-11-30T23:30Z is still November in UTC but already December 1st in Auckland.
        BudgetService svc = listService(Instant.parse("2026-11-30T23:30:00Z"));
        when(userService.resolveZoneId(USER_ID)).thenReturn(ZoneId.of("Pacific/Auckland"));
        when(budgetRepository.findByUserIdAndMonthAndYear(USER_ID, 12, 2026)).thenReturn(List.of());

        BudgetFilterRequest filter = new BudgetFilterRequest(null, null, null);
        assertEquals(0, svc.list(USER_ID, filter).budgets().size());

        verify(budgetRepository).findByUserIdAndMonthAndYear(USER_ID, 12, 2026);
    }

    @Test
    @DisplayName("list with the fallback zone (America/Santiago) resolves the local month")
    void list_fallbackZone_usesSantiago() {
        // 2026-12-01T01:00Z is still November 30th in Santiago (UTC-3 in summer).
        BudgetService svc = listService(Instant.parse("2026-12-01T01:00:00Z"));
        when(userService.resolveZoneId(USER_ID)).thenReturn(ZoneId.of("America/Santiago"));
        when(budgetRepository.findByUserIdAndMonthAndYear(USER_ID, 11, 2026)).thenReturn(List.of());

        svc.list(USER_ID, new BudgetFilterRequest(null, null, null));

        verify(budgetRepository).findByUserIdAndMonthAndYear(USER_ID, 11, 2026);
    }

    @Test
    @DisplayName("list fills only the omitted month or year independently")
    void list_onlyMonthOrOnlyYear_completesTheOther() {
        BudgetService svc = listService(Instant.parse("2026-11-15T12:00:00Z"));
        when(userService.resolveZoneId(USER_ID)).thenReturn(ZoneId.of("UTC"));
        when(budgetRepository.findByUserIdAndMonthAndYear(eq(USER_ID), anyInt(), anyInt())).thenReturn(List.of());

        svc.list(USER_ID, new BudgetFilterRequest(3, null, null));
        svc.list(USER_ID, new BudgetFilterRequest(null, 2030, null));

        verify(budgetRepository).findByUserIdAndMonthAndYear(USER_ID, 3, 2026);
        verify(budgetRepository).findByUserIdAndMonthAndYear(USER_ID, 11, 2030);
    }

    @Test
    @DisplayName("list with an explicit period does not resolve the zone")
    void list_explicitPeriod_skipsZone() {
        BudgetService svc = listService(Instant.parse("2026-11-15T12:00:00Z"));
        when(budgetRepository.findByUserIdAndMonthAndYear(USER_ID, 3, 2026)).thenReturn(List.of());

        svc.list(USER_ID, new BudgetFilterRequest(3, 2026, null));

        verify(userService, never()).resolveZoneId(any());
    }

    @Test
    @DisplayName("list computes spent/remaining/status, filters by status and sorts by category name")
    void list_computesFiltersAndSorts() {
        BudgetService svc = listService(Instant.parse("2026-11-15T12:00:00Z"));
        Budget active = budget(CATEGORY_ID, "100000", 80, 11, 2026);
        Budget alerted = budget(CATEGORY_B, "100000", 80, 11, 2026);
        when(budgetRepository.findByUserIdAndMonthAndYear(USER_ID, 11, 2026))
                .thenReturn(List.of(active, alerted));
        when(transactionService.sumNetExpensesByCategory(eq(USER_ID), anyCollection(), eq(11), eq(2026)))
                .thenReturn(Map.of(CATEGORY_B, new BigDecimal("85000")));
        when(categoryService.getByIds(anyCollection())).thenReturn(Map.of(
                CATEGORY_ID, category(CATEGORY_ID, "Zeta"),
                CATEGORY_B, category(CATEGORY_B, "Alpha")));

        List<BudgetResponse> all = svc.list(USER_ID, new BudgetFilterRequest(11, 2026, null)).budgets();
        assertEquals(List.of("Alpha", "Zeta"), all.stream().map(BudgetResponse::categoryName).toList());
        assertEquals(BudgetStatus.ALERTED, all.get(0).status());
        assertEquals(0, all.get(0).remaining().compareTo(new BigDecimal("15000")));
        assertEquals(BudgetStatus.ACTIVE, all.get(1).status());
        assertEquals(0, all.get(1).spent().compareTo(BigDecimal.ZERO));

        List<BudgetResponse> onlyAlerted =
                svc.list(USER_ID, new BudgetFilterRequest(11, 2026, BudgetStatus.ALERTED)).budgets();
        assertEquals(1, onlyAlerted.size());
        assertEquals("Alpha", onlyAlerted.get(0).categoryName());
    }

    // --- update ---

    private Budget stubExistingBudget(BudgetService svc, Budget existing) {
        when(budgetRepository.findByIdAndUserId(existing.getId(), USER_ID)).thenReturn(Optional.of(existing));
        when(budgetRepository.saveAndFlush(any(Budget.class))).thenAnswer(inv -> inv.getArgument(0));
        when(categoryService.getByIds(anyCollection()))
                .thenReturn(Map.of(CATEGORY_ID, category(CATEGORY_ID, "Food")));
        return existing;
    }

    @Test
    @DisplayName("update with only alertPercent keeps the current amount")
    void update_omittedAmount_keepsAmount() {
        BudgetService svc = listService(Instant.parse("2026-11-15T12:00:00Z"));
        Budget existing = stubExistingBudget(svc, budget(CATEGORY_ID, "100000", 80, 11, 2026));

        BudgetResponse response = svc.update(USER_ID, existing.getId(), new UpdateBudgetRequest(null, 50));

        assertEquals(0, existing.getAmount().compareTo(new BigDecimal("100000")));
        assertEquals(50, existing.getAlertPercent());
        assertEquals(50, response.alertPercent());
    }

    @Test
    @DisplayName("update with only amount keeps the current alertPercent")
    void update_omittedAlertPercent_keepsAlertPercent() {
        BudgetService svc = listService(Instant.parse("2026-11-15T12:00:00Z"));
        Budget existing = stubExistingBudget(svc, budget(CATEGORY_ID, "100000", 80, 11, 2026));

        BudgetResponse response = svc.update(USER_ID, existing.getId(), new UpdateBudgetRequest(new BigDecimal("50000"), null));

        assertEquals(80, existing.getAlertPercent());
        assertEquals(0, response.amount().compareTo(new BigDecimal("50000")));
        assertEquals(0, response.remaining().compareTo(new BigDecimal("50000")));
    }

    @Test
    @DisplayName("update with both fields null changes nothing")
    void update_bothNull_changesNothing() {
        BudgetService svc = listService(Instant.parse("2026-11-15T12:00:00Z"));
        Budget existing = stubExistingBudget(svc, budget(CATEGORY_ID, "100000", 80, 11, 2026));

        svc.update(USER_ID, existing.getId(), new UpdateBudgetRequest(null, null));

        assertEquals(0, existing.getAmount().compareTo(new BigDecimal("100000")));
        assertEquals(80, existing.getAlertPercent());
    }

    @Test
    @DisplayName("update of a missing or foreign budget throws not found without saving")
    void update_notFound_throws() {
        UUID id = UUID.randomUUID();
        when(budgetRepository.findByIdAndUserId(id, USER_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.update(USER_ID, id, new UpdateBudgetRequest(new BigDecimal("1"), 10)));
        verify(budgetRepository, never()).saveAndFlush(any());
    }
}
