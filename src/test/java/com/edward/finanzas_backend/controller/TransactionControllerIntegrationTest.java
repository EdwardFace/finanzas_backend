package com.edward.finanzas_backend.controller;

import com.edward.finanzas_backend.dto.request.CreateAccountRequest;
import com.edward.finanzas_backend.dto.request.CreateTransactionRequest;
import com.edward.finanzas_backend.model.enums.AccountType;
import com.edward.finanzas_backend.model.enums.TransactionType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TransactionControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String accessToken;
    private String accountId;
    private String destAccountId;
    private String incomeCategoryId;
    private String expenseCategoryId;

    @BeforeEach
    void setUp() throws Exception {
        // Register test user
        String registerJson = """
                {
                    "name": "Test User",
                    "email": "transaction-test@example.com",
                    "password": "password123"
                }
                """;

        var registerResponse = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        var regBody = objectMapper.readTree(registerResponse);
        accessToken = regBody.get("accessToken").asText();

        // Create two test accounts for transactions + transfers
        accountId = createAccount("Cuenta Principal");
        destAccountId = createAccount("Cuenta Ahorros");

        // Create categories (INCOME and EXPENSE)
        incomeCategoryId = createCategory("Salario", "INCOME");
        expenseCategoryId = createCategory("Comida", "EXPENSE");
    }

    // ── helpers ──

    private String createAccount(String name) throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateAccountRequest(name, AccountType.CHECKING, "#3366FF", "wallet"));

        var response = mockMvc.perform(post("/accounts")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("id").asText();
    }

    private String createCategory(String name, String type) throws Exception {
        String json = """
                {
                    "name": "%s",
                    "type": "%s"
                }
                """.formatted(name, type);

        var response = mockMvc.perform(post("/categories")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("id").asText();
    }

    private String createTransaction(String type, String acctId, String catId,
                                     String destId, String description) throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateTransactionRequest(
                        java.math.BigDecimal.valueOf(1000),
                        java.time.LocalDate.now(),
                        TransactionType.valueOf(type),
                        UUID.fromString(acctId),
                        catId != null ? UUID.fromString(catId) : null,
                        description,
                        "CLP",
                        destId != null ? UUID.fromString(destId) : null));

        var response = mockMvc.perform(post("/transactions")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(response).get("id").asText();
    }

    // ===============================================================
    // POST — valid
    // ===============================================================

    @Test
    @DisplayName("POST valid income returns 201 with transaction data")
    void create_income_returns201() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateTransactionRequest(
                        java.math.BigDecimal.valueOf(5000),
                        java.time.LocalDate.now(),
                        TransactionType.INCOME,
                        UUID.fromString(accountId),
                        UUID.fromString(incomeCategoryId),
                        "Salary payment",
                        "CLP",
                        null));

        mockMvc.perform(post("/transactions")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.type").value("INCOME"))
                .andExpect(jsonPath("$.amount").value(5000))
                .andExpect(jsonPath("$.accountName").isNotEmpty())
                .andExpect(jsonPath("$.categoryName").isNotEmpty());
    }

    @Test
    @DisplayName("POST valid expense returns 201")
    void create_expense_returns201() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateTransactionRequest(
                        java.math.BigDecimal.valueOf(2500),
                        java.time.LocalDate.now(),
                        TransactionType.EXPENSE,
                        UUID.fromString(accountId),
                        UUID.fromString(expenseCategoryId),
                        "Supermarket",
                        "CLP",
                        null));

        mockMvc.perform(post("/transactions")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("EXPENSE"))
                .andExpect(jsonPath("$.amount").value(2500));
    }

    @Test
    @DisplayName("POST valid transfer returns 201")
    void create_transfer_returns201() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateTransactionRequest(
                        java.math.BigDecimal.valueOf(1000),
                        java.time.LocalDate.now(),
                        TransactionType.TRANSFER,
                        UUID.fromString(accountId),
                        null,
                        "Transfer to savings",
                        "CLP",
                        UUID.fromString(destAccountId)));

        mockMvc.perform(post("/transactions")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("TRANSFER"))
                .andExpect(jsonPath("$.transferToAccountId").value(destAccountId));
    }

    // ===============================================================
    // POST — validation errors
    // ===============================================================

    @Test
    @DisplayName("POST with invalid category type returns 422 INVALID_CATEGORY_TYPE")
    void create_invalidCategoryType_returns422() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateTransactionRequest(
                        java.math.BigDecimal.valueOf(5000),
                        java.time.LocalDate.now(),
                        TransactionType.INCOME,
                        UUID.fromString(accountId),
                        UUID.fromString(expenseCategoryId), // EXPENSE category for INCOME tx
                        "Wrong category",
                        "CLP",
                        null));

        mockMvc.perform(post("/transactions")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_CATEGORY_TYPE"));
    }

    @Test
    @DisplayName("POST transfer to same account returns 422 SAME_ACCOUNT_TRANSFER")
    void create_sameAccountTransfer_returns422() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateTransactionRequest(
                        java.math.BigDecimal.valueOf(1000),
                        java.time.LocalDate.now(),
                        TransactionType.TRANSFER,
                        UUID.fromString(accountId),
                        null,
                        "Same account transfer",
                        "CLP",
                        UUID.fromString(accountId))); // same as source

        mockMvc.perform(post("/transactions")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SAME_ACCOUNT_TRANSFER"));
    }

    @Test
    @DisplayName("POST transfer without transferToAccountId returns 422 VALIDATION_ERROR")
    void create_transferWithoutDestination_returns422() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateTransactionRequest(
                        java.math.BigDecimal.valueOf(1000),
                        java.time.LocalDate.now(),
                        TransactionType.TRANSFER,
                        UUID.fromString(accountId),
                        null,
                        "Transfer without destination",
                        "CLP",
                        null));

        mockMvc.perform(post("/transactions")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("POST income without categoryId returns 422 VALIDATION_ERROR")
    void create_incomeWithoutCategory_returns422() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateTransactionRequest(
                        java.math.BigDecimal.valueOf(1000),
                        java.time.LocalDate.now(),
                        TransactionType.INCOME,
                        UUID.fromString(accountId),
                        null,
                        "Income without category",
                        "CLP",
                        null));

        mockMvc.perform(post("/transactions")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("POST with missing required fields returns 400 VALIDATION_ERROR")
    void create_missingFields_returns400() throws Exception {
        String json = """
                {
                    "amount": 5000,
                    "description": "Missing fields",
                    "currency": "CLP"
                }
                """;

        mockMvc.perform(post("/transactions")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("POST with negative amount returns 400")
    void create_negativeAmount_returns400() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateTransactionRequest(
                        java.math.BigDecimal.valueOf(-500),
                        java.time.LocalDate.now(),
                        TransactionType.INCOME,
                        UUID.fromString(accountId),
                        UUID.fromString(incomeCategoryId),
                        "Negative amount",
                        "CLP",
                        null));

        mockMvc.perform(post("/transactions")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST without JWT returns 401")
    void create_withoutToken_returns401() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateTransactionRequest(
                        java.math.BigDecimal.valueOf(5000),
                        java.time.LocalDate.now(),
                        TransactionType.INCOME,
                        UUID.fromString(accountId),
                        UUID.fromString(incomeCategoryId),
                        "No auth",
                        "CLP",
                        null));

        mockMvc.perform(post("/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isUnauthorized());
    }

    // ===============================================================
    // GET — list
    // ===============================================================

    @Test
    @DisplayName("GET list returns 200 with paginated results")
    void list_withoutFilters_returns200() throws Exception {
        // Create one transaction so list is not empty
        createTransaction("INCOME", accountId, incomeCategoryId, null, "Salary");

        mockMvc.perform(get("/transactions")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.content[0].accountName").isNotEmpty());
    }

    @Test
    @DisplayName("GET list with type filter returns filtered results")
    void list_withTypeFilter_returns200() throws Exception {
        createTransaction("INCOME", accountId, incomeCategoryId, null, "Salary");
        createTransaction("EXPENSE", accountId, expenseCategoryId, null, "Food");

        mockMvc.perform(get("/transactions?type=EXPENSE")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].type").value("EXPENSE"));
    }

    @Test
    @DisplayName("GET list with account filter returns filtered results")
    void list_withAccountFilter_returns200() throws Exception {
        createTransaction("INCOME", accountId, incomeCategoryId, null, "Salary");

        mockMvc.perform(get("/transactions?accountId=" + accountId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @DisplayName("GET list with empty result returns 200 with empty content")
    void list_empty_returns200() throws Exception {
        // No transactions created — should be empty page
        mockMvc.perform(get("/transactions")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("GET list without token returns 401")
    void list_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/transactions"))
                .andExpect(status().isUnauthorized());
    }

    // ===============================================================
    // GET — by ID
    // ===============================================================

    @Test
    @DisplayName("GET by ID owner returns 200")
    void getById_owner_returns200() throws Exception {
        String id = createTransaction("INCOME", accountId, incomeCategoryId, null, "Salary");

        mockMvc.perform(get("/transactions/" + id)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.type").value("INCOME"))
                .andExpect(jsonPath("$.accountName").isNotEmpty());
    }

    @Test
    @DisplayName("GET by ID not found returns 404")
    void getById_notFound_returns404() throws Exception {
        UUID randomId = UUID.randomUUID();

        mockMvc.perform(get("/transactions/" + randomId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET by ID another user returns 404")
    void getById_anotherUser_returns404() throws Exception {
        String id = createTransaction("INCOME", accountId, incomeCategoryId, null, "Salary");

        // Register a second user
        String user2Json = """
                {
                    "name": "User Two",
                    "email": "user-two@example.com",
                    "password": "password123"
                }
                """;
        var user2Response = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(user2Json))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String user2Token = objectMapper.readTree(user2Response).get("accessToken").asText();

        // User 2 tries to access User 1's transaction — must be 404
        mockMvc.perform(get("/transactions/" + id)
                        .header("Authorization", "Bearer " + user2Token))
                .andExpect(status().isNotFound());
    }

    // ===============================================================
    // DELETE — reverse
    // ===============================================================

    @Test
    @DisplayName("DELETE reverse income returns 200 with reversal data")
    void reverse_income_returns200() throws Exception {
        String id = createTransaction("INCOME", accountId, incomeCategoryId, null, "Salary to reverse");

        mockMvc.perform(delete("/transactions/" + id)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isReversal").value(true))
                .andExpect(jsonPath("$.reversedTransactionId").value(id))
                .andExpect(jsonPath("$.type").value("INCOME"));
    }

    @Test
    @DisplayName("DELETE reverse expense returns 200 with reversal data")
    void reverse_expense_returns200() throws Exception {
        String id = createTransaction("EXPENSE", accountId, expenseCategoryId, null, "Expense to reverse");

        mockMvc.perform(delete("/transactions/" + id)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isReversal").value(true))
                .andExpect(jsonPath("$.type").value("EXPENSE"));
    }

    @Test
    @DisplayName("DELETE reverse transfer returns 200 with reversal data")
    void reverse_transfer_returns200() throws Exception {
        String id = createTransaction("TRANSFER", accountId, null, destAccountId, "Transfer to reverse");

        mockMvc.perform(delete("/transactions/" + id)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isReversal").value(true))
                .andExpect(jsonPath("$.type").value("TRANSFER"));
    }

    @Test
    @DisplayName("DELETE already reversed returns 422 TRANSACTION_ALREADY_REVERSED")
    void reverse_alreadyReversed_returns422() throws Exception {
        String id = createTransaction("INCOME", accountId, incomeCategoryId, null, "Will reverse twice");

        // First reversal
        mockMvc.perform(delete("/transactions/" + id)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        // Second reversal — should fail
        mockMvc.perform(delete("/transactions/" + id)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TRANSACTION_ALREADY_REVERSED"));
    }

    @Test
    @DisplayName("DELETE not found returns 404")
    void reverse_notFound_returns404() throws Exception {
        UUID randomId = UUID.randomUUID();

        mockMvc.perform(delete("/transactions/" + randomId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE another user returns 404")
    void reverse_anotherUser_returns404() throws Exception {
        String id = createTransaction("INCOME", accountId, incomeCategoryId, null, "User 1's transaction");

        // Register a second user
        String user2Json = """
                {
                    "name": "User Three",
                    "email": "user-three@example.com",
                    "password": "password123"
                }
                """;
        var user2Response = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(user2Json))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String user2Token = objectMapper.readTree(user2Response).get("accessToken").asText();

        // User 2 tries to reverse User 1's transaction — must be 404
        mockMvc.perform(delete("/transactions/" + id)
                        .header("Authorization", "Bearer " + user2Token))
                .andExpect(status().isNotFound());
    }
}