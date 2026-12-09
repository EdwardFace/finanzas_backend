package com.edward.finanzas_backend.dto.request;

import com.edward.finanzas_backend.model.enums.TransactionType;

import java.time.LocalDate;
import java.util.UUID;

public record TransactionFilterRequest(

        LocalDate from,

        LocalDate to,

        UUID accountId,

        UUID categoryId,

        TransactionType type,

        Integer page,

        Integer size
) {
    public TransactionFilterRequest {
        if (page == null || page < 0) {
            page = 0;
        }
        if (size == null || size <= 0) {
            size = 20;
        }
        if (size > 100) {
            size = 100;
        }
    }
}