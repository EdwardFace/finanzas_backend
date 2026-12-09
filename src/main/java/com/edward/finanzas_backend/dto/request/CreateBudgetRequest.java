package com.edward.finanzas_backend.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateBudgetRequest(

        @NotNull(message = "categoryId is required")
        UUID categoryId,

        @NotNull(message = "amount is required")
        @Positive(message = "amount must be greater than 0")
        @Digits(integer = 13, fraction = 2, message = "amount must have at most 13 integer and 2 decimal digits")
        BigDecimal amount,

        @NotNull(message = "month is required")
        @Min(value = 1, message = "month must be between 1 and 12")
        @Max(value = 12, message = "month must be between 1 and 12")
        Integer month,

        @NotNull(message = "year is required")
        @Min(value = 2000, message = "year must be between 2000 and 2100")
        @Max(value = 2100, message = "year must be between 2000 and 2100")
        Integer year,

        @Min(value = 1, message = "alertPercent must be between 1 and 100")
        @Max(value = 100, message = "alertPercent must be between 1 and 100")
        Integer alertPercent
) {

    public CreateBudgetRequest {
        if (alertPercent == null) {
            alertPercent = 80;
        }
    }
}
