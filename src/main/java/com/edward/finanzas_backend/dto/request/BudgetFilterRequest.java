package com.edward.finanzas_backend.dto.request;

import com.edward.finanzas_backend.model.enums.BudgetStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Optional filters for {@code GET /budgets}. A {@code null} {@code month} or
 * {@code year} defaults to the current value in the user's time zone.
 */
public record BudgetFilterRequest(

        @Min(1) @Max(12)
        Integer month,

        @Min(2000) @Max(2100)
        Integer year,

        BudgetStatus status
) {}
