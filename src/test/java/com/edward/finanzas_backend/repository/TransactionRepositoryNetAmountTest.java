package com.edward.finanzas_backend.repository;

import com.edward.finanzas_backend.model.Transaction;
import com.edward.finanzas_backend.model.enums.TransactionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TransactionRepositoryNetAmountTest {

    private static final LocalDate FROM = LocalDate.of(2026, 11, 1);
    private static final LocalDate TO = LocalDate.of(2026, 11, 30);

    @Autowired
    private TransactionRepository repository;

    private final UUID userId = UUID.randomUUID();
    private final UUID categoryId = UUID.randomUUID();

    private void save(UUID user, UUID category, TransactionType type, String amount, LocalDate date,
                      boolean reversal, String currency) {
        Transaction t = new Transaction();
        t.setUserId(user);
        t.setAccountId(UUID.randomUUID());
        t.setCategoryId(category);
        t.setType(type);
        t.setAmount(new BigDecimal(amount));
        t.setCurrency(currency);
        t.setDate(date);
        t.setReversal(reversal);
        repository.save(t);
    }

    private void expense(String amount, LocalDate date) {
        save(userId, categoryId, TransactionType.EXPENSE, amount, date, false, "CLP");
    }

    private Map<UUID, BigDecimal> sum(UUID user, List<UUID> categories) {
        return repository.sumNetAmountByCategory(user, TransactionType.EXPENSE, categories, FROM, TO).stream()
                .collect(Collectors.toMap(CategoryAmountView::getCategoryId, CategoryAmountView::getSpent));
    }

    private BigDecimal spent() {
        return sum(userId, List.of(categoryId)).get(categoryId);
    }

    @Test
    @DisplayName("original and reversal of the same amount net to 0")
    void originalAndReversal_netZero() {
        expense("40000", LocalDate.of(2026, 11, 10));
        save(userId, categoryId, TransactionType.EXPENSE, "40000", LocalDate.of(2026, 11, 10), true, "CLP");

        assertEquals(0, spent().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("partial reversal subtracts only its amount (70000 - 30000)")
    void partialReversal() {
        expense("40000", LocalDate.of(2026, 11, 5));
        expense("30000", LocalDate.of(2026, 11, 6));
        save(userId, categoryId, TransactionType.EXPENSE, "30000", LocalDate.of(2026, 11, 6), true, "CLP");

        assertEquals(0, spent().compareTo(new BigDecimal("40000")));
    }

    @Test
    @DisplayName("TRANSFER and INCOME rows are excluded")
    void transferAndIncomeExcluded() {
        expense("1000", LocalDate.of(2026, 11, 5));
        save(userId, categoryId, TransactionType.TRANSFER, "5000", LocalDate.of(2026, 11, 5), false, "CLP");
        save(userId, categoryId, TransactionType.INCOME, "7000", LocalDate.of(2026, 11, 5), false, "CLP");

        assertEquals(0, spent().compareTo(new BigDecimal("1000")));
    }

    @Test
    @DisplayName("only the first and last day inclusive are in range; neighbouring months are out")
    void dateRangeBoundaries() {
        expense("100", LocalDate.of(2026, 10, 31));
        expense("200", FROM);
        expense("300", TO);
        expense("400", LocalDate.of(2026, 12, 1));

        assertEquals(0, spent().compareTo(new BigDecimal("500")));
    }

    @Test
    @DisplayName("other users and other categories are excluded")
    void otherUserAndCategoryExcluded() {
        UUID otherCategory = UUID.randomUUID();
        expense("1000", LocalDate.of(2026, 11, 5));
        save(UUID.randomUUID(), categoryId, TransactionType.EXPENSE, "9000", LocalDate.of(2026, 11, 5), false, "CLP");
        save(userId, otherCategory, TransactionType.EXPENSE, "8000", LocalDate.of(2026, 11, 5), false, "CLP");

        Map<UUID, BigDecimal> result = sum(userId, List.of(categoryId));
        assertEquals(1, result.size());
        assertEquals(0, result.get(categoryId).compareTo(new BigDecimal("1000")));
    }

    @Test
    @DisplayName("mixed currencies are summed nominally and results are grouped per category")
    void mixedCurrenciesAndGrouping() {
        UUID otherCategory = UUID.randomUUID();
        expense("1000", LocalDate.of(2026, 11, 5));
        save(userId, categoryId, TransactionType.EXPENSE, "50", LocalDate.of(2026, 11, 6), false, "USD");
        save(userId, otherCategory, TransactionType.EXPENSE, "70", LocalDate.of(2026, 11, 6), false, "CLP");

        Map<UUID, BigDecimal> result = sum(userId, List.of(categoryId, otherCategory));
        assertEquals(0, result.get(categoryId).compareTo(new BigDecimal("1050")));
        assertEquals(0, result.get(otherCategory).compareTo(new BigDecimal("70")));
    }

    @Test
    @DisplayName("a category without transactions is absent from the result")
    void noTransactions_absent() {
        assertTrue(sum(userId, List.of(categoryId)).isEmpty());
    }
}
