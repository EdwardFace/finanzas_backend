package com.edward.finanzas_backend.dto.response;

import com.edward.finanzas_backend.model.enums.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record TransactionResponse(
        UUID id,
        UUID userId,
        UUID accountId,
        String accountName,
        UUID categoryId,
        String categoryName,
        TransactionType type,
        BigDecimal amount,
        String currency,
        LocalDate date,
        String description,
        String receiptUrl,
        UUID transferToAccountId,
        boolean isReversal,
        UUID reversedTransactionId,
        Instant createdAt
) {}