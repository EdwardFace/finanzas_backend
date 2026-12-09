package com.edward.finanzas_backend.model.enums;

public enum AccountType {
    CHECKING,
    VIEW,
    SAVINGS,
    CREDIT_CARD,
    CASH,
    OTHER;

    public boolean allowsNegativeBalance() {
        return this == CREDIT_CARD;
    }
}