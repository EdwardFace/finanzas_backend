package com.edward.finanzas_backend.exception;


/**
 * Thrown when a category's type does not match the expected transaction type.
 * <p>
 * Example: using an {@code INCOME} category for an {@code EXPENSE} transaction.
 */
public class InvalidCategoryTypeException extends BusinessRuleException {

    public InvalidCategoryTypeException(String message) {
        super("INVALID_CATEGORY_TYPE", message);
    }
}