package com.edward.finanzas_backend.dto.response;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        int expiresIn,
        UserSummary user
) {}