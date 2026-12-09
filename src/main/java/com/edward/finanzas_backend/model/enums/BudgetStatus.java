package com.edward.finanzas_backend.model.enums;

import java.math.BigDecimal;

public enum BudgetStatus {
    ACTIVE,
    ALERTED,
    EXCEEDED;

    /**
     * Pure status calculation with exact arithmetic (no division, no rounding).
     * <ol>
     *   <li>{@code EXCEEDED} if {@code spent >= amount}</li>
     *   <li>{@code ALERTED} if {@code spent * 100 >= amount * alertPercent}</li>
     *   <li>{@code ACTIVE} otherwise</li>
     * </ol>
     */
    public static BudgetStatus of(BigDecimal amount, BigDecimal spent, int alertPercent) {
        if (spent.compareTo(amount) >= 0) {
            return EXCEEDED;
        }
        BigDecimal spentScaled = spent.multiply(BigDecimal.valueOf(100));
        BigDecimal threshold = amount.multiply(BigDecimal.valueOf(alertPercent));
        return spentScaled.compareTo(threshold) >= 0 ? ALERTED : ACTIVE;
    }
}
