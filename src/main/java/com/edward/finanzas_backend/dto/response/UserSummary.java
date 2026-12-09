package com.edward.finanzas_backend.dto.response;

import java.util.UUID;

public record UserSummary(UUID id, String name, String email) {}