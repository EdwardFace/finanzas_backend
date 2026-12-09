package com.edward.finanzas_backend.service;

import com.edward.finanzas_backend.dto.request.LoginRequest;
import com.edward.finanzas_backend.dto.request.RegisterRequest;
import com.edward.finanzas_backend.mapper.UserMapper;
import com.edward.finanzas_backend.security.JwtTokenProvider;
import com.edward.finanzas_backend.exception.BusinessRuleException;
import com.edward.finanzas_backend.model.RefreshToken;
import com.edward.finanzas_backend.model.User;
import com.edward.finanzas_backend.model.UserConfig;
import com.edward.finanzas_backend.repository.RefreshTokenRepository;
import com.edward.finanzas_backend.repository.UserConfigRepository;
import com.edward.finanzas_backend.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserConfigRepository userConfigRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider tokenProvider;

    @Mock
    private TokenService tokenService;

    @Spy
    private UserMapper userMapper = new UserMapper(new ObjectMapper());

    @InjectMocks
    private AuthService authService;

    // --- register tests ---

    @Test
    void register_success() {
        var command = new RegisterRequest("John", "john@example.com", "password123");
        UUID userId = UUID.randomUUID();

        when(userRepository.existsByEmailIgnoreCase("john@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed-password");
        when(tokenProvider.generateAccessToken(anyString())).thenReturn("access-token");
        when(tokenProvider.getExpirationMs()).thenReturn(900000L);
        when(tokenService.createRefreshToken(any(UUID.class))).thenReturn("refresh-token");

        doAnswer(inv -> {
            User user = inv.getArgument(0);
            user.setId(userId);
            return user;
        }).when(userRepository).save(any(User.class));

        var result = authService.register(command);

        assertEquals("access-token", result.accessToken());
        assertEquals("refresh-token", result.refreshToken());
        assertEquals(900, result.expiresIn());
        assertNotNull(result.user());
        assertEquals("John", result.user().name());

        verify(userRepository).save(any(User.class));
        verify(userConfigRepository).save(any(UserConfig.class));
        verify(passwordEncoder).encode("password123");
    }

    @Test
    void register_duplicateEmail_throwsBusinessRuleException() {
        var command = new RegisterRequest("John", "john@example.com", "password123");

        when(userRepository.existsByEmailIgnoreCase("john@example.com")).thenReturn(true);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> authService.register(command));

        assertEquals("DUPLICATE_EMAIL", ex.getErrorCode());
        verify(userRepository, never()).save(any(User.class));
    }

    // --- login tests ---

    @Test
    void login_success() {
        UUID userId = UUID.randomUUID();
        var user = new User("John", "john@example.com", "hashed-password");
        user.setId(userId);
        var command = new LoginRequest("john@example.com", "password123");

        when(userRepository.findByEmailIgnoreCase("john@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hashed-password")).thenReturn(true);
        when(tokenProvider.generateAccessToken(anyString())).thenReturn("access-token");
        when(tokenProvider.getExpirationMs()).thenReturn(900000L);
        when(tokenService.createRefreshToken(any(UUID.class))).thenReturn("refresh-token");

        var result = authService.login(command);

        assertNotNull(result);
        assertEquals("access-token", result.accessToken());
        assertEquals("refresh-token", result.refreshToken());
    }

    @Test
    void login_invalidCredentials_userNotFound() {
        var command = new LoginRequest("unknown@example.com", "password123");

        when(userRepository.findByEmailIgnoreCase("unknown@example.com")).thenReturn(Optional.empty());

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> authService.login(command));

        assertEquals("INVALID_CREDENTIALS", ex.getErrorCode());
    }

    @Test
    void login_invalidCredentials_wrongPassword() {
        var user = new User("John", "john@example.com", "hashed-password");
        user.setId(UUID.randomUUID());
        var command = new LoginRequest("john@example.com", "wrongpassword");

        when(userRepository.findByEmailIgnoreCase("john@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrongpassword", "hashed-password")).thenReturn(false);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> authService.login(command));

        assertEquals("INVALID_CREDENTIALS", ex.getErrorCode());
    }

    // --- logout tests ---

    @Test
    void logout_existingToken_revokesToken() {
        var token = new RefreshToken();
        token.setToken("valid-token");
        token.setRevoked(false);

        when(refreshTokenRepository.findByToken("valid-token")).thenReturn(Optional.of(token));

        authService.logout("valid-token");

        assertTrue(token.isRevoked());
        verify(refreshTokenRepository).save(token);
    }

    @Test
    void logout_nonExistentToken_noException() {
        when(refreshTokenRepository.findByToken("invalid-token")).thenReturn(Optional.empty());

        authService.logout("invalid-token");

        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }
}