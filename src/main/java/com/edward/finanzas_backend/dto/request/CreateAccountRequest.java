package com.edward.finanzas_backend.dto.request;

import com.edward.finanzas_backend.model.enums.AccountType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateAccountRequest(
        @NotBlank(message = "name is required")
        @Size(min = 1, max = 50, message = "name must be between 1 and 50 characters")
        String name,

        @NotNull(message = "type is required")
        AccountType type,

        @Pattern(regexp = "^#([A-Fa-f0-9]{6})$", message = "color must be a valid hex color (#RRGGBB)")
        String color,

        @Size(max = 50, message = "icon must be at most 50 characters")
        String icon
) {}