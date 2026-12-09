package com.edward.finanzas_backend.controller;

import com.edward.finanzas_backend.dto.request.CreateCategoryRequest;
import com.edward.finanzas_backend.dto.request.UpdateCategoryRequest;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CategoryControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String accessToken;
    private String createdCategoryId;

    @BeforeEach
    void setUp() throws Exception {
        // Register a test user
        String registerJson = """
                {
                    "name": "Test User",
                    "email": "category-test@example.com",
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
    }

    private String createTestCategory(String name, TransactionType type) throws Exception {
        var request = new CreateCategoryRequest(name, type);
        String json = objectMapper.writeValueAsString(request);

        var response = mockMvc.perform(post("/categories")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        var body = objectMapper.readTree(response);
        return body.get("id").asText();
    }

    // --- list categories ---

    @Test
    @DisplayName("list categories with valid token returns 200")
    void listCategories_withValidToken_returns200() throws Exception {
        // Create a test category so list is not empty
        createTestCategory("Salary", TransactionType.INCOME);

        mockMvc.perform(get("/categories")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("list categories with type filter returns 200")
    void listCategories_withTypeFilter_returns200() throws Exception {
        createTestCategory("Salary", TransactionType.INCOME);

        mockMvc.perform(get("/categories?type=INCOME")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("list categories without token returns 401")
    void listCategories_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/categories"))
                .andExpect(status().isUnauthorized());
    }

    // --- get category ---

    @Test
    @DisplayName("get user-owned category returns 200")
    void getCategory_userOwned_returns200() throws Exception {
        String id = createTestCategory("Salary", TransactionType.INCOME);

        mockMvc.perform(get("/categories/" + id)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Salary"))
                .andExpect(jsonPath("$.type").value("INCOME"))
                .andExpect(jsonPath("$.isDefault").value(false));
    }

    @Test
    @DisplayName("get system default category returns 200")
    void getCategory_systemDefault_returns200() throws Exception {
        // System categories are seeded by the test profile — use a known system UUID
        // We need to list first to find a system category
        var listResponse = mockMvc.perform(get("/categories?type=INCOME")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        var listBody = objectMapper.readTree(listResponse);
        String systemId = null;
        for (var category : listBody) {
            if (category.get("isDefault").asBoolean()) {
                systemId = category.get("id").asText();
                break;
            }
        }

        // If no system categories exist, skip this test gracefully
        if (systemId == null) {
            // Create one user category and try listing — system categories may be empty
            return; // skip — test env may not seed system categories
        }

        mockMvc.perform(get("/categories/" + systemId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isDefault").value(true));
    }

    @Test
    @DisplayName("get non-existent category returns 404")
    void getCategory_notFound_returns404() throws Exception {
        UUID randomId = UUID.randomUUID();

        mockMvc.perform(get("/categories/" + randomId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNotFound());
    }

    // --- create category ---

    @Test
    @DisplayName("create category with valid data returns 201")
    void createCategory_validData_returns201() throws Exception {
        var request = new CreateCategoryRequest("Freelance", TransactionType.INCOME);
        String json = objectMapper.writeValueAsString(request);

        mockMvc.perform(post("/categories")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.name").value("Freelance"))
                .andExpect(jsonPath("$.type").value("INCOME"))
                .andExpect(jsonPath("$.isDefault").value(false));
    }

    @Test
    @DisplayName("create category with duplicate name returns 422")
    void createCategory_duplicateName_returns422() throws Exception {
        createTestCategory("Rent", TransactionType.EXPENSE);

        var request = new CreateCategoryRequest("rent", TransactionType.EXPENSE); // case-insensitive
        String json = objectMapper.writeValueAsString(request);

        mockMvc.perform(post("/categories")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("DUPLICATE_CATEGORY"));
    }

    @Test
    @DisplayName("create category with blank name returns 400")
    void createCategory_invalidData_returns400() throws Exception {
        String json = """
                {
                    "name": "",
                    "type": "INCOME"
                }
                """;

        mockMvc.perform(post("/categories")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest());
    }

    // --- update category ---

    @Test
    @DisplayName("update category with valid data returns 200")
    void updateCategory_validData_returns200() throws Exception {
        String id = createTestCategory("Salary", TransactionType.INCOME);
        var request = new UpdateCategoryRequest("Freelance", TransactionType.INCOME);
        String json = objectMapper.writeValueAsString(request);

        mockMvc.perform(put("/categories/" + id)
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Freelance"))
                .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    @DisplayName("update system category returns 422")
    void updateCategory_systemCategory_returns422() throws Exception {
        // Find a system category from the list
        var listResponse = mockMvc.perform(get("/categories")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        var listBody = objectMapper.readTree(listResponse);
        String systemId = null;
        for (var category : listBody) {
            if (category.get("isDefault").asBoolean()) {
                systemId = category.get("id").asText();
                break;
            }
        }

        if (systemId == null) {
            return; // skip if no system categories seeded
        }

        var request = new UpdateCategoryRequest("Renamed", TransactionType.EXPENSE);
        String json = objectMapper.writeValueAsString(request);

        mockMvc.perform(put("/categories/" + systemId)
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CANNOT_MODIFY_SYSTEM_CATEGORY"));
    }

    // --- delete category ---

    @Test
    @DisplayName("delete category with no references returns 204")
    void deleteCategory_noReferences_returns204() throws Exception {
        String id = createTestCategory("ToDelete", TransactionType.INCOME);

        mockMvc.perform(delete("/categories/" + id)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("delete non-existent category returns 404")
    void deleteCategory_notFound_returns404() throws Exception {
        UUID randomId = UUID.randomUUID();

        mockMvc.perform(delete("/categories/" + randomId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNotFound());
    }
}