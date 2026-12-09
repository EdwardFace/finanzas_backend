package com.edward.finanzas_backend.controller;

import com.edward.finanzas_backend.model.UserConfig;
import com.edward.finanzas_backend.repository.UserConfigRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UserControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserConfigRepository userConfigRepository;

    @Autowired
    private EntityManager entityManager;

    private String accessToken;
    private String refreshToken;
    private UUID userId;

    @BeforeEach
    void setUp() throws Exception {
        String registerJson = """
                {
                    "name": "Profile Test User",
                    "email": "profile-test@example.com",
                    "password": "password123"
                }
                """;

        String body = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode json = objectMapper.readTree(body);
        accessToken = json.get("accessToken").asText();
        refreshToken = json.get("refreshToken").asText();
        userId = UUID.fromString(json.get("user").get("id").asText());
    }

    private MockHttpServletRequestBuilder putMe(String json) {
        return put("/users/me")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);
    }

    @Test
    @DisplayName("GET /users/me returns 200 with nested config")
    void getProfile_returnsProfileWithConfig() throws Exception {
        mockMvc.perform(get("/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.name").value("Profile Test User"))
                .andExpect(jsonPath("$.email").value("profile-test@example.com"))
                .andExpect(jsonPath("$.avatar").doesNotExist())
                .andExpect(jsonPath("$.isActive").value(true))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.config.currency").value("CLP"))
                .andExpect(jsonPath("$.config.language").value("es"))
                .andExpect(jsonPath("$.config.timezone").value("America/Santiago"))
                .andExpect(jsonPath("$.config.preferences").isMap());
    }

    @Test
    @DisplayName("GET and PUT /users/me without token return 401")
    void profile_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/users/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/users/me").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("PUT omitted avatar keeps it, explicit null clears it")
    void updateProfile_avatarOmittedVsNull() throws Exception {
        mockMvc.perform(putMe("{\"avatar\": \"a.png\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar").value("a.png"));

        mockMvc.perform(putMe("{\"name\": \"New Name\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.avatar").value("a.png"));

        mockMvc.perform(putMe("{\"avatar\": null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar").doesNotExist())
                .andExpect(jsonPath("$.name").value("New Name"));
    }

    @Test
    @DisplayName("PUT ignores isActive and email")
    void updateProfile_isActiveAndEmailIgnored() throws Exception {
        mockMvc.perform(putMe("{\"isActive\": false, \"email\": \"hacker@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isActive").value(true))
                .andExpect(jsonPath("$.email").value("profile-test@example.com"));
    }

    @Test
    @DisplayName("PUT with name out of range returns 400 VALIDATION_ERROR")
    void updateProfile_invalidName_returns400() throws Exception {
        mockMvc.perform(putMe("{\"name\": \"ab\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(putMe("{\"name\": \"" + "x".repeat(101) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("PUT with avatar over 500 chars returns 400 VALIDATION_ERROR (spike 1.2)")
    void updateProfile_avatarTooLong_returns400() throws Exception {
        mockMvc.perform(putMe("{\"avatar\": \"" + "x".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(putMe("{\"avatar\": \"" + "x".repeat(500) + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("PUT with malformed JSON returns 400 VALIDATION_ERROR")
    void updateProfile_malformedJson_returns400() throws Exception {
        mockMvc.perform(putMe("{\"name\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("PUT with wrong-typed fields or non-object body returns 400 VALIDATION_ERROR")
    void updateProfile_wrongTypes_returns400() throws Exception {
        for (String body : new String[] {"{\"name\": []}", "{\"avatar\": {}}", "[]"}) {
            mockMvc.perform(putMe(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    @DisplayName("failed PUT validation leaves the stored profile unchanged")
    void updateProfile_invalidRequest_doesNotChangeData() throws Exception {
        mockMvc.perform(putMe("{\"name\": \"ab\", \"avatar\": \"changed.png\"}"))
                .andExpect(status().isBadRequest());
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Profile Test User"))
                .andExpect(jsonPath("$.avatar").doesNotExist());
    }

    @Test
    @DisplayName("PUT by one user does not change another user's profile")
    void updateProfile_twoUsersAreIsolated() throws Exception {
        String registerB = """
                {
                    "name": "Other User",
                    "email": "other-user@example.com",
                    "password": "password123"
                }
                """;
        String bodyB = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerB))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String tokenB = objectMapper.readTree(bodyB).get("accessToken").asText();

        mockMvc.perform(put("/users/me")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Renamed B\", \"avatar\": \"b.png\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed B"));
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.name").value("Profile Test User"))
                .andExpect(jsonPath("$.avatar").doesNotExist());
    }

    @Test
    @DisplayName("GET /users/me lazily creates missing user_configs with defaults")
    void getProfile_missingConfig_createdLazilyWithDefaults() throws Exception {
        UserConfig existing = userConfigRepository.findByUserId(userId).orElseThrow();
        userConfigRepository.delete(existing);
        userConfigRepository.flush();
        entityManager.clear();
        org.junit.jupiter.api.Assertions.assertTrue(userConfigRepository.findByUserId(userId).isEmpty());

        mockMvc.perform(get("/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.config.currency").value("CLP"))
                .andExpect(jsonPath("$.config.language").value("es"))
                .andExpect(jsonPath("$.config.timezone").value("America/Santiago"))
                .andExpect(jsonPath("$.config.preferences").isMap())
                .andExpect(jsonPath("$.config.preferences").isEmpty());

        entityManager.flush();
        entityManager.clear();
        org.junit.jupiter.api.Assertions.assertTrue(userConfigRepository.findByUserId(userId).isPresent());
    }

    @Test
    @DisplayName("explicit avatar null persists across a fresh read")
    void updateProfile_avatarNull_persistsAfterClear() throws Exception {
        mockMvc.perform(putMe("{\"avatar\": \"a.png\"}")).andExpect(status().isOk());
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(putMe("{\"avatar\": null}")).andExpect(status().isOk());
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar").doesNotExist())
                .andExpect(jsonPath("$.name").value("Profile Test User"));
    }

    @Test
    @DisplayName("preferences survive an H2 round-trip as a JSON object (spike 1.3)")
    void getProfile_preferencesRoundTrip() throws Exception {
        UserConfig config = userConfigRepository.findByUserId(userId).orElseThrow();
        config.setPreferences("{\"theme\":\"dark\",\"nested\":{\"a\":1}}");
        userConfigRepository.saveAndFlush(config);
        entityManager.clear();

        mockMvc.perform(get("/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.config.preferences.theme").value("dark"))
                .andExpect(jsonPath("$.config.preferences.nested.a").value(1));
    }

    private MockHttpServletRequestBuilder putPassword(String json) {
        return put("/users/me/password")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);
    }

    private String passwordJson(String current, String next) {
        return "{\"currentPassword\": \"" + current + "\", \"newPassword\": \"" + next + "\"}";
    }

    private ResultActions refresh(String token) throws Exception {
        return mockMvc.perform(post("/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\": \"" + token + "\"}"));
    }

    private ResultActions login(String password) throws Exception {
        return mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"profile-test@example.com\", \"password\": \"" + password + "\"}"));
    }

    @Test
    @DisplayName("PUT /users/me/password returns AuthResponse; old refresh rejected, new refresh survives")
    void changePassword_success_revokesOldAndKeepsNewRefresh() throws Exception {
        String body = mockMvc.perform(putPassword(passwordJson("password123", "newpassword456")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andExpect(jsonPath("$.refreshToken").exists())
                .andExpect(jsonPath("$.user.id").value(userId.toString()))
                .andReturn().getResponse().getContentAsString();
        String newRefresh = objectMapper.readTree(body).get("refreshToken").asText();
        assertNotEquals(refreshToken, newRefresh);
        entityManager.flush();
        entityManager.clear();

        refresh(refreshToken).andExpect(status().isUnauthorized());
        refresh(newRefresh).andExpect(status().isOk());

        login("newpassword456").andExpect(status().isOk());
        login("password123").andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("PUT password with wrong current password returns 400 and does not revoke tokens")
    void changePassword_wrongCurrent_returns400WithoutRevoking() throws Exception {
        mockMvc.perform(putPassword(passwordJson("wrongpassword", "newpassword456")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CURRENT_PASSWORD"));
        entityManager.flush();
        entityManager.clear();

        refresh(refreshToken).andExpect(status().isOk());
        login("password123").andExpect(status().isOk());
    }

    @Test
    @DisplayName("PUT password equal to current returns 422 PASSWORD_UNCHANGED")
    void changePassword_sameAsCurrent_returns422() throws Exception {
        mockMvc.perform(putPassword(passwordJson("password123", "password123")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PASSWORD_UNCHANGED"));
    }

    @Test
    @DisplayName("PUT password with invalid or missing fields returns 400 VALIDATION_ERROR")
    void changePassword_invalidBody_returns400() throws Exception {
        for (String body : new String[] {
                passwordJson("password123", "short"),
                passwordJson("password123", "x".repeat(101)),
                "{\"currentPassword\": \"password123\"}",
                "{\"newPassword\": \"newpassword456\"}",
                passwordJson("", "newpassword456")}) {
            mockMvc.perform(putPassword(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    @DisplayName("PUT password without token returns 401")
    void changePassword_withoutToken_returns401() throws Exception {
        mockMvc.perform(put("/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(passwordJson("password123", "newpassword456")))
                .andExpect(status().isUnauthorized());
    }

    // ---- config ----

    private MockHttpServletRequestBuilder putConfig(String json) {
        return put("/users/me/config")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);
    }

    private ResultActions getConfig() throws Exception {
        return mockMvc.perform(get("/users/me/config").header("Authorization", "Bearer " + accessToken));
    }

    private void deleteConfigRow() {
        userConfigRepository.findByUserId(userId).ifPresent(userConfigRepository::delete);
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("GET config with missing row creates defaults")
    void getConfig_missingRow_createsDefaults() throws Exception {
        deleteConfigRow();

        getConfig()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("CLP"))
                .andExpect(jsonPath("$.language").value("es"))
                .andExpect(jsonPath("$.timezone").value("America/Santiago"))
                .andExpect(jsonPath("$.preferences").isMap());
    }

    @Test
    @DisplayName("PUT config partial update keeps omitted fields")
    void updateConfig_partial_keepsOthers() throws Exception {
        mockMvc.perform(putConfig("{\"currency\": \"USD\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.language").value("es"))
                .andExpect(jsonPath("$.timezone").value("America/Santiago"));

        mockMvc.perform(putConfig("{\"language\": \"en\", \"timezone\": \"Europe/Madrid\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.language").value("en"))
                .andExpect(jsonPath("$.timezone").value("Europe/Madrid"));
    }

    @Test
    @DisplayName("PUT config with missing row creates it and applies the change")
    void updateConfig_missingRow_createsAndApplies() throws Exception {
        deleteConfigRow();

        mockMvc.perform(putConfig("{\"currency\": \"EUR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.language").value("es"));
    }

    @Test
    @DisplayName("PUT config with invalid values returns 400 and changes nothing")
    void updateConfig_invalidValues_returns400() throws Exception {
        for (String body : new String[] {
                "{\"currency\": \"GBP\"}",
                "{\"language\": \"fr\"}",
                "{\"timezone\": \"Mars/Base\"}",
                "{\"timezone\": \"+03:00\"}",
                "{\"currency\": \"USD\", \"language\": \"fr\"}"}) {
            mockMvc.perform(putConfig(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }

        getConfig()
                .andExpect(jsonPath("$.currency").value("CLP"))
                .andExpect(jsonPath("$.language").value("es"))
                .andExpect(jsonPath("$.timezone").value("America/Santiago"));
    }

    @Test
    @DisplayName("PUT config currency change leaves existing account balance and transaction amount untouched")
    void updateConfig_currencyChange_doesNotAlterExistingAmounts() throws Exception {
        String accountId = createdId(post("/accounts"), "{\"name\": \"Main\", \"type\": \"CHECKING\"}");
        String categoryId = createdId(post("/categories"), "{\"name\": \"Salary\", \"type\": \"INCOME\"}");
        String txId = createdId(post("/transactions"), """
                {"amount": 1500, "date": "%s", "type": "INCOME", "accountId": "%s",
                 "categoryId": "%s", "description": "pay", "currency": "CLP"}
                """.formatted(java.time.LocalDate.now(), accountId, categoryId));

        String balanceBefore = readField(get("/accounts/" + accountId), "balance");
        String amountBefore = readField(get("/transactions/" + txId), "amount");
        String currencyBefore = readField(get("/transactions/" + txId), "currency");

        mockMvc.perform(putConfig("{\"currency\": \"USD\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("USD"));
        entityManager.flush();
        entityManager.clear();

        assertEquals(0, new java.math.BigDecimal(balanceBefore)
                .compareTo(new java.math.BigDecimal(readField(get("/accounts/" + accountId), "balance"))));
        assertEquals(0, new java.math.BigDecimal(amountBefore)
                .compareTo(new java.math.BigDecimal(readField(get("/transactions/" + txId), "amount"))));
        assertEquals(currencyBefore, readField(get("/transactions/" + txId), "currency"));
        assertEquals(0, new java.math.BigDecimal(amountBefore).compareTo(java.math.BigDecimal.valueOf(1500)));
        assertEquals(0, new java.math.BigDecimal(balanceBefore).compareTo(java.math.BigDecimal.valueOf(1500)));
    }

    private String createdId(MockHttpServletRequestBuilder builder, String json) throws Exception {
        String body = mockMvc.perform(builder
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asText();
    }

    private String readField(MockHttpServletRequestBuilder builder, String field) throws Exception {
        String body = mockMvc.perform(builder.header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get(field).asText();
    }

    @Test
    @DisplayName("PUT config preferences follow JSON Merge Patch and round-trip")
    void updateConfig_preferencesMerge_roundTrip() throws Exception {
        mockMvc.perform(putConfig("{\"preferences\": {\"a\": 1, \"b\": 2, \"nested\": {\"x\": 1, \"y\": 2}}}"))
                .andExpect(status().isOk());

        mockMvc.perform(putConfig(
                        "{\"preferences\": {\"b\": null, \"c\": 3, \"nested\": {\"y\": null, \"z\": 9}}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferences.a").value(1))
                .andExpect(jsonPath("$.preferences.b").doesNotExist())
                .andExpect(jsonPath("$.preferences.c").value(3))
                .andExpect(jsonPath("$.preferences.nested.x").value(1))
                .andExpect(jsonPath("$.preferences.nested.y").doesNotExist())
                .andExpect(jsonPath("$.preferences.nested.z").value(9));

        entityManager.flush();
        entityManager.clear();

        getConfig()
                .andExpect(jsonPath("$.preferences.a").value(1))
                .andExpect(jsonPath("$.preferences.nested.z").value(9));

        // omitting preferences keeps them
        mockMvc.perform(putConfig("{\"currency\": \"USD\"}"))
                .andExpect(jsonPath("$.preferences.a").value(1));
    }

    @Test
    @DisplayName("PUT config with root null or non-object preferences returns 400 and changes nothing")
    void updateConfig_invalidPreferencesRoot_returns400() throws Exception {
        mockMvc.perform(putConfig("{\"preferences\": {\"a\": 1}}")).andExpect(status().isOk());

        for (String body : new String[] {
                "{\"currency\": \"USD\", \"preferences\": null}",
                "{\"currency\": \"USD\", \"preferences\": [1, 2]}",
                "{\"currency\": \"USD\", \"preferences\": 5}",
                "{\"currency\": \"USD\", \"preferences\": \"text\"}"}) {
            mockMvc.perform(putConfig(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }

        getConfig()
                .andExpect(jsonPath("$.currency").value("CLP"))
                .andExpect(jsonPath("$.preferences.a").value(1));
    }

    @Test
    @DisplayName("PUT config preferences over the size or depth limit returns 400 and keeps previous value")
    void updateConfig_preferencesOverLimits_returns400() throws Exception {
        mockMvc.perform(putConfig("{\"preferences\": {\"a\": 1}}")).andExpect(status().isOk());

        mockMvc.perform(putConfig("{\"preferences\": {\"big\": \"" + "x".repeat(9000) + "\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(putConfig("{\"preferences\": {\"k\":{\"b\":{\"c\":{\"d\":{\"e\":{}}}}}}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        getConfig().andExpect(jsonPath("$.preferences.a").value(1));
    }

    @Test
    @DisplayName("PUT config preferences at exact depth and size limits are accepted; one over is rejected")
    void updateConfig_preferencesBoundaries() throws Exception {
        mockMvc.perform(putConfig("{\"preferences\": {\"a\": 1}}")).andExpect(status().isOk());

        // depth 6 rejected, previous kept
        mockMvc.perform(putConfig("{\"preferences\": {\"k\":{\"b\":{\"c\":{\"d\":{\"e\":{}}}}}}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        getConfig().andExpect(jsonPath("$.preferences.a").value(1));

        // merged result {"a":1,"k":"..."} serialized compactly
        int fixed = "{\"a\":1,\"k\":\"\"}".length();
        int max = 8 * 1024;
        mockMvc.perform(putConfig("{\"preferences\": {\"k\": \"" + "x".repeat(max - fixed + 1) + "\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        getConfig().andExpect(jsonPath("$.preferences.k").doesNotExist());

        // multibyte: 4100 chars but 8200 bytes
        mockMvc.perform(putConfig("{\"preferences\": {\"k\": \"" + "ñ".repeat(4100) + "\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        getConfig().andExpect(jsonPath("$.preferences.k").doesNotExist());

        // exactly 8192 bytes accepted
        mockMvc.perform(putConfig("{\"preferences\": {\"k\": \"" + "x".repeat(max - fixed) + "\"}}"))
                .andExpect(status().isOk());

        // depth 5 accepted (k removed to stay under the size limit)
        mockMvc.perform(putConfig("{\"preferences\": {\"k\": null, \"d\":{\"b\":{\"c\":{\"d\":{\"e\":1}}}}}}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Config endpoints without token return 401")
    void config_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/users/me/config")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/users/me/config").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
