package com.edward.finanzas_backend.exception;

public class InvalidCurrentPasswordException extends BusinessRuleException {

    public InvalidCurrentPasswordException() {
        super("INVALID_CURRENT_PASSWORD", "Current password is incorrect");
    }
}
