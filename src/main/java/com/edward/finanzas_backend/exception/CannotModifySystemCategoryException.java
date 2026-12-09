package com.edward.finanzas_backend.exception;


public class CannotModifySystemCategoryException extends BusinessRuleException {

    public CannotModifySystemCategoryException(String message) {
        super("CANNOT_MODIFY_SYSTEM_CATEGORY", message);
    }
}