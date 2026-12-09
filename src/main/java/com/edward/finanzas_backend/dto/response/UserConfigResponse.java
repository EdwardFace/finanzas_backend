package com.edward.finanzas_backend.dto.response;

import com.fasterxml.jackson.databind.JsonNode;

public record UserConfigResponse(String currency, String language, String timezone, JsonNode preferences) {}
