package com.edward.finanzas_backend.exception;

public class DuplicateBudgetException extends BusinessRuleException {

    public DuplicateBudgetException(String message) {
        super("DUPLICATE_BUDGET", message);
    }
}
