package com.edward.finanzas_backend.dto.request;

import jakarta.validation.constraints.Size;
import org.openapitools.jackson.nullable.JsonNullable;

public record UpdateProfileRequest(
        @Size(min = 3, max = 100) String name,
        JsonNullable<@Size(max = 500) String> avatar) {}
