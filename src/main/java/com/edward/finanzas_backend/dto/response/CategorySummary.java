package com.edward.finanzas_backend.dto.response;

import com.edward.finanzas_backend.model.enums.TransactionType;

import java.util.UUID;

public record CategorySummary(
        UUID id,
        String name,
        TransactionType type,
        String icon,
        String color,
        boolean isDefault
) {}