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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AccountControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String accessToken;
    private String sourceAccountId;
    private String destAccountId;

    @BeforeEach
    void setUp() throws Exception {
        String registerJson = """
                {
                    "name": "Account Test User",
                    "email": "account-test@example.com",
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

        accessToken = objectMapper.readTree(registerResponse).get("accessToken").asText();
        sourceAccountId = createAccount("Source");
        destAccountId = createAccount("Destination");
    }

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

    @Test
    @DisplayName("DELETE account that is the destination of a transfer returns 422 ACCOUNT_HAS_TRANSACTIONS")
    void delete_transferDestinationAccount_returns422() throws Exception {
        String json = objectMapper.writeValueAsString(
                new CreateTransactionRequest(
                        BigDecimal.valueOf(1000),
                        LocalDate.now(),
                        TransactionType.TRANSFER,
                        UUID.fromString(sourceAccountId),
                        null,
                        "transfer",
                        "CLP",
                        UUID.fromString(destAccountId)));

        mockMvc.perform(post("/transactions")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/accounts/" + destAccountId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ACCOUNT_HAS_TRANSACTIONS"));
    }
}
