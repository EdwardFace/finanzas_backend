package com.edward.finanzas_backend.dto.response;

import com.edward.finanzas_backend.model.enums.AccountType;

import java.math.BigDecimal;
import java.util.UUID;

public record AccountSummary(
        UUID id,
        String name,
        AccountType type,
        BigDecimal balance,
        String currency,
        boolean isActive,
        String color,
        String icon
) {}