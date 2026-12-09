package com.edward.finanzas_backend.dto.response;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String name,
        String email,
        String avatar,
        boolean isActive,
        Instant createdAt,
        UserConfigResponse config) {}
