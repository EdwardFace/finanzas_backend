package com.edward.finanzas_backend.service;

import com.edward.finanzas_backend.dto.request.ChangePasswordRequest;
import com.edward.finanzas_backend.dto.request.UpdateProfileRequest;
import com.edward.finanzas_backend.dto.request.UpdateUserConfigRequest;
import com.edward.finanzas_backend.dto.response.AuthResponse;
import com.edward.finanzas_backend.dto.response.UserConfigResponse;
import com.edward.finanzas_backend.dto.response.UserResponse;
import com.edward.finanzas_backend.exception.BusinessRuleException;
import com.edward.finanzas_backend.exception.InvalidCurrentPasswordException;
import com.edward.finanzas_backend.exception.InvalidPreferencesException;
import com.edward.finanzas_backend.exception.ResourceNotFoundException;
import com.edward.finanzas_backend.mapper.UserMapper;
import com.edward.finanzas_backend.model.User;
import com.edward.finanzas_backend.model.UserConfig;
import com.edward.finanzas_backend.repository.UserConfigRepository;
import com.edward.finanzas_backend.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.openapitools.jackson.nullable.JsonNullable;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserConfigRepository userConfigRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    @Mock
    private AuthService authService;

    @Spy
    private UserMapper userMapper = new UserMapper(new ObjectMapper());

    @InjectMocks
    private UserService userService;

    private final UUID userId = UUID.randomUUID();

    private User userWithAvatar() {
        User user = new User("Old Name", "u@example.com", "hash");
        user.setAvatar("a.png");
        return user;
    }

    private void stubUserAndConfig(User user) {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userConfigRepository.findByUserId(userId)).thenReturn(Optional.of(new UserConfig()));
    }

    @Test
    void updateProfile_avatarOmitted_keepsAvatar() {
        stubUserAndConfig(userWithAvatar());

        UserResponse response = userService.updateProfile(userId,
                new UpdateProfileRequest("New Name", JsonNullable.undefined()));

        assertEquals("New Name", response.name());
        assertEquals("a.png", response.avatar());
    }

    @Test
    void updateProfile_avatarJavaNull_keepsAvatar() {
        stubUserAndConfig(userWithAvatar());

        UserResponse response = userService.updateProfile(userId, new UpdateProfileRequest("New Name", null));

        assertEquals("a.png", response.avatar());
    }

    @Test
    void updateProfile_avatarExplicitNull_clearsAvatarAndKeepsName() {
        stubUserAndConfig(userWithAvatar());

        UserResponse response = userService.updateProfile(userId,
                new UpdateProfileRequest(null, JsonNullable.of(null)));

        assertNull(response.avatar());
        assertEquals("Old Name", response.name());
    }

    @Test
    void updateProfile_avatarValue_setsAvatar() {
        stubUserAndConfig(userWithAvatar());

        UserResponse response = userService.updateProfile(userId,
                new UpdateProfileRequest(null, JsonNullable.of("b.png")));

        assertEquals("b.png", response.avatar());
    }

    @Test
    void getProfile_missingConfigRow_createsDefaults() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(userWithAvatar()));
        when(userConfigRepository.findByUserId(userId)).thenReturn(Optional.empty());
        when(userConfigRepository.save(any(UserConfig.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = userService.getProfile(userId);

        ArgumentCaptor<UserConfig> captor = ArgumentCaptor.forClass(UserConfig.class);
        verify(userConfigRepository).save(captor.capture());
        assertEquals(userId, captor.getValue().getUserId());
        assertEquals("CLP", response.config().currency());
        assertEquals("es", response.config().language());
        assertEquals("America/Santiago", response.config().timezone());
        assertTrue(response.config().preferences().isObject());
        assertEquals(0, response.config().preferences().size());
    }

    @Test
    void getProfile_existingConfig_doesNotCreateRow() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(userWithAvatar()));
        when(userConfigRepository.findByUserId(userId)).thenReturn(Optional.of(new UserConfig()));

        userService.getProfile(userId);

        verify(userConfigRepository, never()).save(any());
    }

    @Test
    void getProfile_userNotFound_throws() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> userService.getProfile(userId));
    }

    @Test
    void changePassword_wrongCurrent_throwsAndDoesNotRevokeOrChange() {
        User user = userWithAvatar();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        assertThrows(InvalidCurrentPasswordException.class,
                () -> userService.changePassword(userId, new ChangePasswordRequest("wrong", "newpassword1")));

        assertEquals("hash", user.getPassword());
        verify(tokenService, never()).revokeAllForUser(any());
        verify(authService, never()).issueTokens(any());
    }

    @Test
    void changePassword_sameAsCurrent_throwsPasswordUnchanged() {
        User user = userWithAvatar();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("samepass1", "hash")).thenReturn(true);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> userService.changePassword(userId, new ChangePasswordRequest("samepass1", "samepass1")));

        assertEquals("PASSWORD_UNCHANGED", ex.getErrorCode());
        verify(tokenService, never()).revokeAllForUser(any());
        verify(authService, never()).issueTokens(any());
    }

    @Test
    void changePassword_success_encodesRevokesThenIssues() {
        User user = userWithAvatar();
        AuthResponse expected = new AuthResponse("access", "refresh", 900, null);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("oldpass12", "hash")).thenReturn(true);
        when(passwordEncoder.matches("newpass12", "hash")).thenReturn(false);
        when(passwordEncoder.encode("newpass12")).thenReturn("new-hash");
        when(authService.issueTokens(user)).thenReturn(expected);

        AuthResponse result = userService.changePassword(userId, new ChangePasswordRequest("oldpass12", "newpass12"));

        assertEquals(expected, result);
        assertEquals("new-hash", user.getPassword());
        InOrder order = inOrder(tokenService, authService);
        order.verify(tokenService).revokeAllForUser(userId);
        order.verify(authService).issueTokens(user);
    }

    // ---- config ----

    private JsonNode json(String raw) throws Exception {
        return new ObjectMapper().readTree(raw);
    }

    private UserConfig configWithPreferences(String preferences) {
        UserConfig config = new UserConfig();
        config.setPreferences(preferences);
        when(userConfigRepository.findByUserId(userId)).thenReturn(Optional.of(config));
        lenient().when(userConfigRepository.save(any(UserConfig.class))).thenAnswer(inv -> inv.getArgument(0));
        return config;
    }

    @Test
    void mergePatch_addsReplacesAndRemovesKeys() throws Exception {
        JsonNode result = UserService.mergePatch(json("{\"a\":1,\"b\":2}"), (ObjectNode) json("{\"b\":null,\"c\":3}"));

        assertEquals(json("{\"a\":1,\"c\":3}"), result);
    }

    @Test
    void mergePatch_mergesNestedObjectsAndReplacesArrays() throws Exception {
        JsonNode target = json("{\"n\":{\"x\":1,\"y\":2},\"l\":[1,2]}");
        JsonNode result = UserService.mergePatch(target, (ObjectNode) json("{\"n\":{\"y\":null,\"z\":3},\"l\":[9]}"));

        assertEquals(json("{\"n\":{\"x\":1,\"z\":3},\"l\":[9]}"), result);
        // the target must not be mutated
        assertEquals(json("{\"n\":{\"x\":1,\"y\":2},\"l\":[1,2]}"), target);
    }

    @Test
    void updateConfig_nullOrNonObjectPreferences_throwsAndChangesNothing() throws Exception {
        UserConfig config = configWithPreferences("{\"a\":1}");

        for (String raw : new String[] {"null", "[1]", "5", "\"s\""}) {
            JsonNode node = json(raw);
            assertThrows(InvalidPreferencesException.class, () -> userService.updateConfig(userId,
                    new UpdateUserConfigRequest("USD", null, null, node)));
        }
        assertEquals("CLP", config.getCurrency());
        assertEquals("{\"a\":1}", config.getPreferences());
    }

    @Test
    void updateConfig_omittedPreferences_keepsPreferencesAndAppliesSentFields() {
        UserConfig config = configWithPreferences("{\"a\":1}");

        userService.updateConfig(userId, new UpdateUserConfigRequest("EUR", null, null, null));

        assertEquals("EUR", config.getCurrency());
        assertEquals("es", config.getLanguage());
        assertEquals("{\"a\":1}", config.getPreferences());
    }

    @Test
    void updateConfig_exceedsDepth_throwsAndKeepsPrevious() throws Exception {
        UserConfig config = configWithPreferences("{}");
        JsonNode tooDeep = json("{\"a\":{\"b\":{\"c\":{\"d\":{\"e\":{}}}}}}");
        JsonNode maxDepth = json("{\"a\":{\"b\":{\"c\":{\"d\":1}}}}");

        assertThrows(InvalidPreferencesException.class, () -> userService.updateConfig(userId,
                new UpdateUserConfigRequest(null, null, null, tooDeep)));
        assertEquals("{}", config.getPreferences());

        userService.updateConfig(userId, new UpdateUserConfigRequest(null, null, null, maxDepth));
        assertEquals("{\"a\":{\"b\":{\"c\":{\"d\":1}}}}", config.getPreferences());
    }

    @Test
    void updateConfig_exceedsSize_throwsAndKeepsPrevious() throws Exception {
        UserConfig config = configWithPreferences("{\"a\":1}");
        JsonNode big = json("{\"big\":\"" + "x".repeat(UserService.MAX_PREFERENCES_BYTES) + "\"}");

        assertThrows(InvalidPreferencesException.class, () -> userService.updateConfig(userId,
                new UpdateUserConfigRequest(null, null, null, big)));
        assertEquals("{\"a\":1}", config.getPreferences());
    }

    @Test
    void updateConfig_depthBoundary_5Accepted_6Rejected() throws Exception {
        UserConfig config = configWithPreferences("{\"a\":1}");
        JsonNode depth6 = json("{\"a\":{\"b\":{\"c\":{\"d\":{\"e\":{}}}}}}");
        JsonNode depth5 = json("{\"a\":{\"b\":{\"c\":{\"d\":{\"e\":1}}}}}");

        assertThrows(InvalidPreferencesException.class, () -> userService.updateConfig(userId,
                new UpdateUserConfigRequest(null, null, null, depth6)));
        assertEquals("{\"a\":1}", config.getPreferences());

        userService.updateConfig(userId, new UpdateUserConfigRequest(null, null, null, depth5));
        assertEquals("{\"a\":{\"b\":{\"c\":{\"d\":{\"e\":1}}}}}", config.getPreferences());
    }

    @Test
    void updateConfig_arraysCountTowardDepth() throws Exception {
        UserConfig config = configWithPreferences("{}");
        // root object = 1, each nested array adds 1
        JsonNode depth6 = json("{\"a\":[[[[[1]]]]]}");
        JsonNode depth5 = json("{\"a\":[[[[1]]]]}");

        assertThrows(InvalidPreferencesException.class, () -> userService.updateConfig(userId,
                new UpdateUserConfigRequest(null, null, null, depth6)));
        assertEquals("{}", config.getPreferences());

        userService.updateConfig(userId, new UpdateUserConfigRequest(null, null, null, depth5));
        assertEquals("{\"a\":[[[[1]]]]}", config.getPreferences());
    }

    @Test
    void updateConfig_sizeBoundary_8192BytesAccepted_8193Rejected() throws Exception {
        UserConfig config = configWithPreferences("{}");
        // {"k":"..."} adds 8 bytes of wrapper around the value
        int overhead = "{\"k\":\"\"}".length();
        JsonNode exact = json("{\"k\":\"" + "x".repeat(UserService.MAX_PREFERENCES_BYTES - overhead) + "\"}");
        JsonNode over = json("{\"k\":\"" + "x".repeat(UserService.MAX_PREFERENCES_BYTES - overhead + 1) + "\"}");

        assertThrows(InvalidPreferencesException.class, () -> userService.updateConfig(userId,
                new UpdateUserConfigRequest(null, null, null, over)));
        assertEquals("{}", config.getPreferences());

        userService.updateConfig(userId, new UpdateUserConfigRequest(null, null, null, exact));
        assertEquals(UserService.MAX_PREFERENCES_BYTES,
                config.getPreferences().getBytes(StandardCharsets.UTF_8).length);
    }

    @Test
    void updateConfig_multibyteContent_isMeasuredInBytesNotChars() throws Exception {
        UserConfig config = configWithPreferences("{\"a\":1}");
        // 4100 chars (< 8192) but 8200 UTF-8 bytes (> 8192)
        String value = "ñ".repeat(4100);
        JsonNode multibyte = json("{\"k\":\"" + value + "\"}");
        assertTrue(value.length() <= UserService.MAX_PREFERENCES_BYTES);

        assertThrows(InvalidPreferencesException.class, () -> userService.updateConfig(userId,
                new UpdateUserConfigRequest(null, null, null, multibyte)));
        assertEquals("{\"a\":1}", config.getPreferences());
    }

    @Test
    void updateConfig_patchReplacesTypeBetweenScalarArrayAndObject() throws Exception {
        UserConfig config = configWithPreferences("{\"arr\":[1,2],\"num\":5,\"obj\":{\"x\":1}}");

        userService.updateConfig(userId, new UpdateUserConfigRequest(null, null, null,
                json("{\"arr\":{\"k\":1},\"num\":{\"k\":2},\"obj\":[7]}")));

        assertEquals(json("{\"arr\":{\"k\":1},\"num\":{\"k\":2},\"obj\":[7]}"), json(config.getPreferences()));

        userService.updateConfig(userId, new UpdateUserConfigRequest(null, null, null,
                json("{\"arr\":[3],\"num\":9}")));

        assertEquals(json("{\"arr\":[3],\"num\":9,\"obj\":[7]}"), json(config.getPreferences()));
    }

    @Test
    void getConfig_missingRow_createsDefaults() {
        when(userConfigRepository.findByUserId(userId)).thenReturn(Optional.empty());
        when(userConfigRepository.save(any(UserConfig.class))).thenAnswer(inv -> inv.getArgument(0));

        UserConfigResponse result = userService.getConfig(userId);

        assertEquals("CLP", result.currency());
        assertEquals("es", result.language());
        assertEquals("America/Santiago", result.timezone());
        assertEquals(0, result.preferences().size());
        verify(userConfigRepository).save(any(UserConfig.class));
    }

    @Test
    void resolveZoneId_configuredZone_returnsIt() {
        UserConfig config = new UserConfig();
        config.setTimezone("Pacific/Auckland");
        when(userConfigRepository.findByUserId(userId)).thenReturn(Optional.of(config));

        assertEquals(ZoneId.of("Pacific/Auckland"), userService.resolveZoneId(userId));
    }

    @Test
    void resolveZoneId_missingRow_fallsBackWithoutCreatingRow() {
        when(userConfigRepository.findByUserId(userId)).thenReturn(Optional.empty());

        assertEquals(ZoneId.of("America/Santiago"), userService.resolveZoneId(userId));
        verify(userConfigRepository, never()).save(any(UserConfig.class));
    }

    @Test
    void resolveZoneId_invalidZone_fallsBack() {
        UserConfig config = new UserConfig();
        config.setTimezone("Not/AZone");
        when(userConfigRepository.findByUserId(userId)).thenReturn(Optional.of(config));

        assertEquals(ZoneId.of("America/Santiago"), userService.resolveZoneId(userId));
    }
}
