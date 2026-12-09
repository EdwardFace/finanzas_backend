package com.edward.finanzas_backend.service;

import com.edward.finanzas_backend.exception.BusinessRuleException;
import com.edward.finanzas_backend.model.RefreshToken;
import com.edward.finanzas_backend.repository.RefreshTokenRepository;
import com.edward.finanzas_backend.security.JwtTokenProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@Transactional
public class TokenService {

    private final JwtTokenProvider tokenProvider;
    private final RefreshTokenRepository refreshTokenRepository;

    public TokenService(JwtTokenProvider tokenProvider,
                        RefreshTokenRepository refreshTokenRepository) {
        this.tokenProvider = tokenProvider;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    public String createRefreshToken(UUID userId) {
        return createRefreshTokenEntity(userId).getToken();
    }

    public RefreshToken validateAndRotate(String token) {
        RefreshToken existing = refreshTokenRepository.findByToken(token)
                .orElseThrow(() -> new BusinessRuleException(
                        "INVALID_REFRESH_TOKEN", "Refresh token not found"));

        if (existing.isRevoked() || existing.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessRuleException(
                    "REFRESH_TOKEN_EXPIRED_OR_REVOKED", "Refresh token is expired or revoked");
        }

        existing.setRevoked(true);
        refreshTokenRepository.save(existing);

        return createRefreshTokenEntity(existing.getUserId());
    }

    public void revokeAllForUser(UUID userId) {
        refreshTokenRepository.deleteByUserId(userId);
    }

    private RefreshToken createRefreshTokenEntity(UUID userId) {
        String token = UUID.randomUUID().toString();
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUserId(userId);
        refreshToken.setToken(token);
        refreshToken.setExpiresAt(Instant.now().plusMillis(tokenProvider.getRefreshExpirationMs()));
        refreshToken.setRevoked(false);
        return refreshTokenRepository.save(refreshToken);
    }
}
