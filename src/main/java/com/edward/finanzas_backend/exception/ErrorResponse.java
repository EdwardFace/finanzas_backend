package com.edward.finanzas_backend.exception;

import java.time.Instant;
import java.util.Map;

public record ErrorResponse(
        String error,
        String message,
        String code,
        Map<String, String> fieldErrors,
        Instant timestamp
) {
    public static ErrorResponse of(String error, String message, String code) {
        return new ErrorResponse(error, message, code, null, Instant.now());
    }
}