package com.edward.finanzas_backend.exception;


public class CategoryInUseException extends BusinessRuleException {

    public CategoryInUseException(String message) {
        super("CATEGORY_IN_USE", message);
    }
}