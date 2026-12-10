package com.edward.finanzas_backend.controller;

import com.edward.finanzas_backend.model.Category;
import com.edward.finanzas_backend.model.Transaction;
import com.edward.finanzas_backend.model.enums.TransactionType;
import com.edward.finanzas_backend.repository.CategoryRepository;
import com.edward.finanzas_backend.repository.TransactionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BudgetControllerIntegrationTest {

    // 2026-11-15 12:00 in America/Santiago (UTC-3 during DST): far from any month boundary in UTC or Santiago.
    private static final Instant FIXED_INSTANT = Instant.parse("2026-11-15T15:00:00Z");
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("America/Santiago");

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(FIXED_INSTANT, ZoneId.of("UTC"));
        }
    }

    @Autowired
    private Clock clock;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    private UUID userId;
    private UUID otherUserId;
    private String token;
    private String otherToken;
    private String expenseCategoryId;

    @BeforeEach
    void setUp() throws Exception {
        token = register("budget-a@example.com", true);
        otherToken = register("budget-b@example.com", false);
        expenseCategoryId = createCategory(token, "Food", "EXPENSE");
    }

    private String register(String email, boolean first) throws Exception {
        String json = "{\"name\":\"Budget User\",\"email\":\"" + email + "\",\"password\":\"password123\"}";
        String body = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(objectMapper.readTree(body).get("user").get("id").asText());
        if (first) {
            userId = id;
        } else {
            otherUserId = id;
        }
        return objectMapper.readTree(body).get("accessToken").asText();
    }

    private String createCategory(String bearer, String name, String type) throws Exception {
        String json = "{\"name\":\"" + name + "\",\"type\":\"" + type + "\"}";
        String body = mockMvc.perform(post("/categories")
                        .header("Authorization", "Bearer " + bearer)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asText();
    }

    private String systemExpenseCategory() {
        Category c = new Category();
        c.setUserId(null);
        c.setName("System Expense");
        c.setType(TransactionType.EXPENSE);
        c.setDefault(true);
        return categoryRepository.save(c).getId().toString();
    }

    private String body(String categoryId, String amount, Object month, Object year, Object alertPercent) {
        StringBuilder sb = new StringBuilder("{");
        if (categoryId != null) sb.append("\"categoryId\":\"").append(categoryId).append("\",");
        if (amount != null) sb.append("\"amount\":").append(amount).append(",");
        if (month != null) sb.append("\"month\":").append(month).append(",");
        if (year != null) sb.append("\"year\":").append(year).append(",");
        if (alertPercent != null) sb.append("\"alertPercent\":").append(alertPercent).append(",");
        if (sb.charAt(sb.length() - 1) == ',') sb.setLength(sb.length() - 1);
        return sb.append("}").toString();
    }

    private ResultActions postBudget(String bearer, String json) throws Exception {
        MockHttpServletRequestBuilder req = post("/budgets")
                .contentType(MediaType.APPLICATION_JSON).content(json);
        if (bearer != null) {
            req = req.header("Authorization", "Bearer " + bearer);
        }
        return mockMvc.perform(req);
    }

    private String createBudget(String bearer, String categoryId, int month, int year) throws Exception {
        String res = postBudget(bearer, body(categoryId, "100000", month, year, null))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asText();
    }

    // --- create ---

    @Test
    @DisplayName("create with defaults returns 201 and alertPercent 80")
    void create_defaults_returns201() throws Exception {
        postBudget(token, body(expenseCategoryId, "100000", 11, 2026, null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.categoryId").value(expenseCategoryId))
                .andExpect(jsonPath("$.categoryName").value("Food"))
                .andExpect(jsonPath("$.amount").value(100000))
                .andExpect(jsonPath("$.alertPercent").value(80))
                .andExpect(jsonPath("$.month").value(11))
                .andExpect(jsonPath("$.year").value(2026));
    }

    @Test
    @DisplayName("create with a system category returns 201")
    void create_systemCategory_returns201() throws Exception {
        postBudget(token, body(systemExpenseCategory(), "5000", 11, 2026, null))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("create accepts past and future months")
    void create_pastAndFuture_returns201() throws Exception {
        postBudget(token, body(expenseCategoryId, "1000", 1, 2020, null)).andExpect(status().isCreated());
        postBudget(token, body(expenseCategoryId, "1000", 1, 2090, null)).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("create accepts boundary values for month, year and alertPercent")
    void create_boundaries_returns201() throws Exception {
        postBudget(token, body(expenseCategoryId, "1", 1, 2000, 1)).andExpect(status().isCreated());
        postBudget(token, body(expenseCategoryId, "1", 12, 2100, 100)).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("create rejects invalid values with 400 VALIDATION_ERROR")
    void create_invalid_returns400() throws Exception {
        String[] bad = {
                body(expenseCategoryId, "0", 11, 2026, null),
                body(expenseCategoryId, "-5", 11, 2026, null),
                body(expenseCategoryId, "10.123", 11, 2026, null),
                body(expenseCategoryId, "1000", 0, 2026, null),
                body(expenseCategoryId, "1000", 13, 2026, null),
                body(expenseCategoryId, "1000", 11, 1999, null),
                body(expenseCategoryId, "1000", 11, 2101, null),
                body(expenseCategoryId, "1000", 11, 2026, 0),
                body(expenseCategoryId, "1000", 11, 2026, 101),
                body(null, "1000", 11, 2026, null),
                body(expenseCategoryId, null, 11, 2026, null),
                body(expenseCategoryId, "1000", null, 2026, null),
                body(expenseCategoryId, "1000", 11, null, null)
        };
        for (String json : bad) {
            postBudget(token, json)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    @DisplayName("create with an INCOME category returns 422 INVALID_CATEGORY_TYPE")
    void create_incomeCategory_returns422() throws Exception {
        String income = createCategory(token, "Salary", "INCOME");
        postBudget(token, body(income, "1000", 11, 2026, null))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_CATEGORY_TYPE"));
    }

    @Test
    @DisplayName("create with a missing or foreign category returns 404")
    void create_unknownOrForeignCategory_returns404() throws Exception {
        postBudget(token, body(UUID.randomUUID().toString(), "1000", 11, 2026, null))
                .andExpect(status().isNotFound());
        String foreign = createCategory(otherToken, "Other Food", "EXPENSE");
        postBudget(token, body(foreign, "1000", 11, 2026, null))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("create duplicate returns 409 DUPLICATE_BUDGET")
    void create_duplicate_returns409() throws Exception {
        createBudget(token, expenseCategoryId, 11, 2026);
        postBudget(token, body(expenseCategoryId, "1000", 11, 2026, null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_BUDGET"));
    }

    @Test
    @DisplayName("same category in another month or year returns 201")
    void create_otherPeriod_returns201() throws Exception {
        createBudget(token, expenseCategoryId, 11, 2026);
        createBudget(token, expenseCategoryId, 12, 2026);
        createBudget(token, expenseCategoryId, 11, 2027);
    }

    @Test
    @DisplayName("same system category and period for different users returns 201")
    void create_systemCategoryDifferentUsers_returns201() throws Exception {
        String system = systemExpenseCategory();
        createBudget(otherToken, system, 11, 2026);
        createBudget(token, system, 11, 2026);
    }

    @Test
    @DisplayName("create without token returns 401")
    void create_withoutToken_returns401() throws Exception {
        postBudget(null, body(expenseCategoryId, "1000", 11, 2026, null))
                .andExpect(status().isUnauthorized());
    }

    // --- delete ---

    @Test
    @DisplayName("delete own budget returns 204 and the period can be recreated")
    void delete_own_returns204AndRecreate() throws Exception {
        String id = createBudget(token, expenseCategoryId, 11, 2026);

        mockMvc.perform(delete("/budgets/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        createBudget(token, expenseCategoryId, 11, 2026);
    }

    @Test
    @DisplayName("delete missing or foreign budget returns 404 and leaves the foreign one intact")
    void delete_missingOrForeign_returns404() throws Exception {
        mockMvc.perform(delete("/budgets/" + UUID.randomUUID()).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        String foreignCategory = createCategory(otherToken, "Other Food", "EXPENSE");
        String foreignBudget = createBudget(otherToken, foreignCategory, 11, 2026);

        mockMvc.perform(delete("/budgets/" + foreignBudget).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/budgets/" + foreignBudget).header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("delete without token returns 401")
    void delete_withoutToken_returns401() throws Exception {
        mockMvc.perform(delete("/budgets/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
    }

    // --- category interaction ---

    @Test
    @DisplayName("deleting a category with a budget returns 422 CATEGORY_IN_USE, then 204 after the budget is removed")
    void deleteCategory_withBudget_returns422ThenAllowed() throws Exception {
        String budgetId = createBudget(token, expenseCategoryId, 11, 2026);

        mockMvc.perform(delete("/categories/" + expenseCategoryId).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CATEGORY_IN_USE"));

        mockMvc.perform(delete("/budgets/" + budgetId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/categories/" + expenseCategoryId).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    // --- list / calculated fields ---

    private void addTransaction(UUID user, String categoryId, TransactionType type, String amount,
                                LocalDate date, boolean reversal) {
        Transaction t = new Transaction();
        t.setUserId(user);
        t.setAccountId(UUID.randomUUID());
        t.setCategoryId(UUID.fromString(categoryId));
        t.setType(type);
        t.setAmount(new BigDecimal(amount));
        t.setDate(date);
        t.setReversal(reversal);
        transactionRepository.save(t);
    }

    private void addExpense(String categoryId, String amount, LocalDate date) {
        addTransaction(userId, categoryId, TransactionType.EXPENSE, amount, date, false);
    }

    private ResultActions getBudgets(String bearer, String query) throws Exception {
        MockHttpServletRequestBuilder req = get("/budgets" + query);
        if (bearer != null) {
            req = req.header("Authorization", "Bearer " + bearer);
        }
        return mockMvc.perform(req);
    }

    @Test
    @DisplayName("create response includes spent=0, remaining=amount and status ACTIVE with all eleven fields")
    void create_returnsCalculatedFields() throws Exception {
        postBudget(token, body(expenseCategoryId, "100000", 11, 2026, null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(11))
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.categoryId").value(expenseCategoryId))
                .andExpect(jsonPath("$.categoryName").value("Food"))
                .andExpect(jsonPath("$.amount").value(100000))
                .andExpect(jsonPath("$.spent").value(0))
                .andExpect(jsonPath("$.remaining").value(100000))
                .andExpect(jsonPath("$.alertPercent").value(80))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.month").value(11))
                .andExpect(jsonPath("$.year").value(2026));
    }

    @Test
    @DisplayName("GET without params returns only the current month in the default zone")
    void list_defaultPeriod_returnsCurrentMonth() throws Exception {
        LocalDate today = LocalDate.now(clock.withZone(DEFAULT_ZONE));
        YearMonth other = YearMonth.of(today.getYear(), today.getMonth()).plusMonths(1);
        createBudget(token, expenseCategoryId, today.getMonthValue(), today.getYear());
        createBudget(token, createCategory(token, "Other", "EXPENSE"), other.getMonthValue(), other.getYear());

        getBudgets(token, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.budgets.length()").value(1))
                .andExpect(jsonPath("$.budgets[0].month").value(today.getMonthValue()))
                .andExpect(jsonPath("$.budgets[0].year").value(today.getYear()));
    }

    @Test
    @DisplayName("GET with an explicit period returns only that period")
    void list_explicitPeriod() throws Exception {
        createBudget(token, expenseCategoryId, 3, 2026);
        createBudget(token, expenseCategoryId, 4, 2026);

        getBudgets(token, "?month=3&year=2026")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.budgets.length()").value(1))
                .andExpect(jsonPath("$.budgets[0].month").value(3));
    }

    @Test
    @DisplayName("GET with no budgets returns 200 and an empty list")
    void list_empty() throws Exception {
        getBudgets(token, "?month=1&year=2030")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.budgets.length()").value(0));
    }

    @Test
    @DisplayName("GET returns only the authenticated user's budgets")
    void list_onlyOwn() throws Exception {
        createBudget(token, expenseCategoryId, 11, 2026);
        createBudget(otherToken, createCategory(otherToken, "Other Food", "EXPENSE"), 11, 2026);

        getBudgets(token, "?month=11&year=2026")
                .andExpect(jsonPath("$.budgets.length()").value(1))
                .andExpect(jsonPath("$.budgets[0].categoryName").value("Food"));
    }

    @Test
    @DisplayName("GET without token returns 401")
    void list_withoutToken_returns401() throws Exception {
        getBudgets(null, "").andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET with invalid status, month, year or format returns 400 VALIDATION_ERROR")
    void list_invalidParams_returns400() throws Exception {
        for (String query : new String[]{"?status=FOO", "?month=13", "?month=0", "?year=1999",
                "?year=2101", "?month=abc", "?year=20x6"}) {
            getBudgets(token, query)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    @DisplayName("GET computes spent, remaining and status from net expenses of the period")
    void list_computesSpentRemainingStatus() throws Exception {
        String other = createCategory(token, "Other", "EXPENSE");
        createBudget(token, expenseCategoryId, 11, 2026);
        addExpense(expenseCategoryId, "30000", LocalDate.of(2026, 11, 1));
        addExpense(expenseCategoryId, "60000", LocalDate.of(2026, 11, 30));
        addExpense(expenseCategoryId, "20000", LocalDate.of(2026, 11, 15));
        addTransaction(userId, expenseCategoryId, TransactionType.EXPENSE, "20000",
                LocalDate.of(2026, 11, 15), true);
        addExpense(expenseCategoryId, "99999", LocalDate.of(2026, 12, 1));
        addExpense(other, "99999", LocalDate.of(2026, 11, 10));
        addTransaction(otherUserId, expenseCategoryId, TransactionType.EXPENSE, "99999",
                LocalDate.of(2026, 11, 10), false);

        getBudgets(token, "?month=11&year=2026")
                .andExpect(jsonPath("$.budgets[0].spent").value(90000))
                .andExpect(jsonPath("$.budgets[0].remaining").value(10000))
                .andExpect(jsonPath("$.budgets[0].status").value("ALERTED"));
    }

    @Test
    @DisplayName("GET reports a negative remaining and EXCEEDED when spending passes the amount")
    void list_negativeRemaining() throws Exception {
        createBudget(token, expenseCategoryId, 11, 2026);
        addExpense(expenseCategoryId, "130000", LocalDate.of(2026, 11, 10));

        getBudgets(token, "?month=11&year=2026")
                .andExpect(jsonPath("$.budgets[0].spent").value(130000))
                .andExpect(jsonPath("$.budgets[0].remaining").value(-30000))
                .andExpect(jsonPath("$.budgets[0].status").value("EXCEEDED"));
    }

    @Test
    @DisplayName("GET filters by calculated status")
    void list_filterByStatus() throws Exception {
        String second = createCategory(token, "Second", "EXPENSE");
        String third = createCategory(token, "Third", "EXPENSE");
        createBudget(token, expenseCategoryId, 11, 2026);
        createBudget(token, second, 11, 2026);
        createBudget(token, third, 11, 2026);
        addExpense(second, "85000", LocalDate.of(2026, 11, 10));
        addExpense(third, "100000", LocalDate.of(2026, 11, 10));

        getBudgets(token, "?month=11&year=2026&status=ALERTED")
                .andExpect(jsonPath("$.budgets.length()").value(1))
                .andExpect(jsonPath("$.budgets[0].categoryName").value("Second"))
                .andExpect(jsonPath("$.budgets[0].status").value("ALERTED"));
        getBudgets(token, "?month=11&year=2026")
                .andExpect(jsonPath("$.budgets.length()").value(3))
                .andExpect(jsonPath("$.budgets[0].categoryName").value("Food"))
                .andExpect(jsonPath("$.budgets[1].categoryName").value("Second"))
                .andExpect(jsonPath("$.budgets[2].categoryName").value("Third"));
    }

    // --- update ---

    private ResultActions putBudget(String bearer, String id, String json) throws Exception {
        MockHttpServletRequestBuilder req = put("/budgets/" + id)
                .contentType(MediaType.APPLICATION_JSON).content(json);
        if (bearer != null) {
            req = req.header("Authorization", "Bearer " + bearer);
        }
        return mockMvc.perform(req);
    }

    @Test
    @DisplayName("PUT updates amount and alertPercent and recalculates status")
    void update_amountAndAlert_recalculatesStatus() throws Exception {
        String id = createBudget(token, expenseCategoryId, 11, 2026);
        addExpense(expenseCategoryId, "60000", LocalDate.of(2026, 11, 10));

        putBudget(token, id, "{\"amount\":70000,\"alertPercent\":90}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(11))
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.amount").value(70000))
                .andExpect(jsonPath("$.alertPercent").value(90))
                .andExpect(jsonPath("$.spent").value(60000))
                .andExpect(jsonPath("$.remaining").value(10000))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        putBudget(token, id, "{\"alertPercent\":80}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ALERTED"));

        putBudget(token, id, "{\"amount\":50000}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remaining").value(-10000))
                .andExpect(jsonPath("$.status").value("EXCEEDED"));
    }

    @Test
    @DisplayName("PUT omitting a field keeps its current value")
    void update_omittedFields_keepValues() throws Exception {
        String id = createBudget(token, expenseCategoryId, 11, 2026);

        putBudget(token, id, "{\"amount\":5000}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(5000))
                .andExpect(jsonPath("$.alertPercent").value(80));
        putBudget(token, id, "{\"alertPercent\":60}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(5000))
                .andExpect(jsonPath("$.alertPercent").value(60));
    }

    @Test
    @DisplayName("PUT with an empty body returns 200 without changes")
    void update_emptyBody_returns200Unchanged() throws Exception {
        String id = createBudget(token, expenseCategoryId, 11, 2026);

        putBudget(token, id, "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(100000))
                .andExpect(jsonPath("$.alertPercent").value(80));
    }

    @Test
    @DisplayName("PUT ignores categoryId, month and year in the body")
    void update_immutableFields_areIgnored() throws Exception {
        String id = createBudget(token, expenseCategoryId, 11, 2026);
        String otherCategory = createCategory(token, "Other", "EXPENSE");

        putBudget(token, id, "{\"categoryId\":\"" + otherCategory + "\",\"month\":3,\"year\":2030}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(expenseCategoryId))
                .andExpect(jsonPath("$.month").value(11))
                .andExpect(jsonPath("$.year").value(2026))
                .andExpect(jsonPath("$.amount").value(100000));
    }

    @Test
    @DisplayName("PUT with invalid values returns 400 VALIDATION_ERROR")
    void update_invalid_returns400() throws Exception {
        String id = createBudget(token, expenseCategoryId, 11, 2026);

        for (String json : new String[]{"{\"amount\":0}", "{\"amount\":-1}", "{\"alertPercent\":101}",
                "{\"alertPercent\":0}"}) {
            putBudget(token, id, json)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    @DisplayName("PUT on a missing or foreign budget returns 404 and leaves the foreign one untouched")
    void update_missingOrForeign_returns404() throws Exception {
        putBudget(token, UUID.randomUUID().toString(), "{\"amount\":1}").andExpect(status().isNotFound());

        String foreignCategory = createCategory(otherToken, "Other Food", "EXPENSE");
        String foreignBudget = createBudget(otherToken, foreignCategory, 11, 2026);

        putBudget(token, foreignBudget, "{\"amount\":1,\"alertPercent\":5}").andExpect(status().isNotFound());

        getBudgets(otherToken, "?month=11&year=2026")
                .andExpect(jsonPath("$.budgets[0].amount").value(100000))
                .andExpect(jsonPath("$.budgets[0].alertPercent").value(80));
    }

    @Test
    @DisplayName("PUT without token returns 401")
    void update_withoutToken_returns401() throws Exception {
        putBudget(null, UUID.randomUUID().toString(), "{}").andExpect(status().isUnauthorized());
    }
}
