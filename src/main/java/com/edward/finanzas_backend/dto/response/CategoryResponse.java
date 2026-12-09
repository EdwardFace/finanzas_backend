package com.edward.finanzas_backend.dto.response;

import com.edward.finanzas_backend.model.enums.TransactionType;

import java.time.Instant;
import java.util.UUID;

public record CategoryResponse(
        UUID id,
        String name,
        TransactionType type,
        String icon,
        String color,
        boolean isDefault,
        Instant createdAt,
        Instant updatedAt
) {}