package com.edward.finanzas_backend.service;

import com.edward.finanzas_backend.dto.request.LoginRequest;
import com.edward.finanzas_backend.dto.request.RegisterRequest;
import com.edward.finanzas_backend.dto.response.AuthResponse;
import com.edward.finanzas_backend.exception.BusinessRuleException;
import com.edward.finanzas_backend.mapper.UserMapper;
import com.edward.finanzas_backend.model.RefreshToken;
import com.edward.finanzas_backend.model.User;
import com.edward.finanzas_backend.model.UserConfig;
import com.edward.finanzas_backend.repository.RefreshTokenRepository;
import com.edward.finanzas_backend.repository.UserConfigRepository;
import com.edward.finanzas_backend.repository.UserRepository;
import com.edward.finanzas_backend.security.JwtTokenProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final UserConfigRepository userConfigRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final TokenService tokenService;
    private final UserMapper userMapper;

    public AuthService(UserRepository userRepository,
                       UserConfigRepository userConfigRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider tokenProvider,
                       TokenService tokenService,
                       UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userConfigRepository = userConfigRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.tokenService = tokenService;
        this.userMapper = userMapper;
    }

    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new BusinessRuleException("DUPLICATE_EMAIL", "Email already registered");
        }

        User user = new User(
                request.name(),
                request.email(),
                passwordEncoder.encode(request.password())
        );
        User saved = userRepository.save(user);

        UserConfig config = new UserConfig();
        config.setUserId(saved.getId());
        config.setCurrency("CLP");
        config.setLanguage("es");
        config.setTimezone("America/Santiago");
        config.setPreferences("{}");
        userConfigRepository.save(config);

        return issueTokens(saved);
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email())
                .orElseThrow(() -> new BusinessRuleException(
                        "INVALID_CREDENTIALS", "Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BusinessRuleException("INVALID_CREDENTIALS", "Invalid email or password");
        }

        if (!user.isActive()) {
            throw new BusinessRuleException("USER_INACTIVE", "User account is inactive");
        }

        return issueTokens(user);
    }

    public AuthResponse refreshToken(String token) {
        RefreshToken rotated = tokenService.validateAndRotate(token);
        String accessToken = tokenProvider.generateAccessToken(rotated.getUserId().toString());
        String newRefreshToken = rotated.getToken();

        User user = userRepository.findById(rotated.getUserId())
                .orElseThrow(() -> new BusinessRuleException(
                        "USER_NOT_FOUND", "User associated with token no longer exists"));

        return buildAuthResponse(accessToken, newRefreshToken, user);
    }

    public void logout(String refreshToken) {
        refreshTokenRepository.findByToken(refreshToken).ifPresent(token -> {
            token.setRevoked(true);
            refreshTokenRepository.save(token);
        });
    }

    public AuthResponse issueTokens(User user) {
        String accessToken = tokenProvider.generateAccessToken(user.getId().toString());
        String refreshToken = tokenService.createRefreshToken(user.getId());
        return buildAuthResponse(accessToken, refreshToken, user);
    }

    private AuthResponse buildAuthResponse(String accessToken, String refreshToken, User user) {
        return new AuthResponse(
                accessToken,
                refreshToken,
                (int) (tokenProvider.getExpirationMs() / 1000),
                userMapper.toSummary(user)
        );
    }
}
