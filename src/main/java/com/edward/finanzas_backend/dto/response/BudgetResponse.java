package com.edward.finanzas_backend.dto.response;

import com.edward.finanzas_backend.model.enums.BudgetStatus;

import java.math.BigDecimal;
import java.util.UUID;

public record BudgetResponse(
        UUID id,
        UUID categoryId,
        String categoryName,
        String categoryIcon,
        BigDecimal amount,
        BigDecimal spent,
        BigDecimal remaining,
        int alertPercent,
        BudgetStatus status,
        int month,
        int year
) {}
