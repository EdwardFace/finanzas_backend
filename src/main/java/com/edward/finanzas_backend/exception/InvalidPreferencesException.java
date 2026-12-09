package com.edward.finanzas_backend.exception;

/** Thrown when a preferences patch is not an object or the merged result exceeds the allowed size or depth. */
public class InvalidPreferencesException extends RuntimeException {

    public InvalidPreferencesException(String message) {
        super(message);
    }
}
