package com.edward.finanzas_backend.dto.request;

import com.edward.finanzas_backend.model.enums.TransactionType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreateTransactionRequest(

        @NotNull(message = "amount is required")
        @Positive(message = "amount must be greater than 0")
        BigDecimal amount,

        @NotNull(message = "date is required")
        LocalDate date,

        @NotNull(message = "type is required")
        TransactionType type,

        @NotNull(message = "accountId is required")
        UUID accountId,

        UUID categoryId,

        @Size(max = 500, message = "description must be at most 500 characters")
        String description,

        String currency,

        UUID transferToAccountId
) {}