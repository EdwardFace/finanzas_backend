package com.edward.finanzas_backend.dto.request;

import com.edward.finanzas_backend.validation.ValidTimezone;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.Pattern;

/**
 * Partial update. Omitted fields keep their value. {@code preferences} is a JSON Merge Patch (RFC 7386);
 * an explicit JSON null arrives as a NullNode and is rejected by the service.
 */
public record UpdateUserConfigRequest(
        @Pattern(regexp = "CLP|USD|EUR", message = "Currency must be one of CLP, USD, EUR") String currency,
        @Pattern(regexp = "es|en", message = "Language must be one of es, en") String language,
        @ValidTimezone String timezone,
        JsonNode preferences) {}
