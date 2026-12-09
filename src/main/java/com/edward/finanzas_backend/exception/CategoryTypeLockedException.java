package com.edward.finanzas_backend.exception;


public class CategoryTypeLockedException extends BusinessRuleException {

    public CategoryTypeLockedException(String message) {
        super("CATEGORY_TYPE_LOCKED", message);
    }
}