package com.edward.finanzas_backend.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.ZoneId;
import java.util.Set;

public class TimezoneValidator implements ConstraintValidator<ValidTimezone, String> {

    private static final Set<String> AVAILABLE_ZONES = Set.copyOf(ZoneId.getAvailableZoneIds());

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // null means "omitted": the field keeps its current value
        return value == null || AVAILABLE_ZONES.contains(value);
    }
}
