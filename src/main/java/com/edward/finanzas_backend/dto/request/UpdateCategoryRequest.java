package com.edward.finanzas_backend.dto.request;

import com.edward.finanzas_backend.model.enums.TransactionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateCategoryRequest(
        @NotBlank(message = "name is required")
        @Size(min = 1, max = 50, message = "name must be between 1 and 50 characters")
        String name,

        @NotNull(message = "type is required")
        TransactionType type
) {}