package com.edward.finanzas_backend.dto.response;

import com.edward.finanzas_backend.model.enums.AccountType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        String name,
        AccountType type,
        BigDecimal balance,
        String currency,
        String color,
        String icon,
        boolean isActive,
        Instant createdAt,
        Instant updatedAt
) {}