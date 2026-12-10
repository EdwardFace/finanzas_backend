package com.edward.finanzas_backend.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Partial update of a budget. A {@code null} field keeps the current value.
 * {@code categoryId}, {@code month} and {@code year} are intentionally not
 * declared: they are immutable and are ignored if sent, regardless of the
 * global {@code FAIL_ON_UNKNOWN_PROPERTIES} setting.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UpdateBudgetRequest(

        @Positive(message = "amount must be greater than 0")
        @Digits(integer = 13, fraction = 2, message = "amount must have at most 13 integer and 2 decimal digits")
        BigDecimal amount,

        @Min(value = 1, message = "alertPercent must be between 1 and 100")
        @Max(value = 100, message = "alertPercent must be between 1 and 100")
        Integer alertPercent
) {
}
