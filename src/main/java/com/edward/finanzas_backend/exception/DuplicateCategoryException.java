package com.edward.finanzas_backend.exception;


public class DuplicateCategoryException extends BusinessRuleException {

    public DuplicateCategoryException(String message) {
        super("DUPLICATE_CATEGORY", message);
    }
}