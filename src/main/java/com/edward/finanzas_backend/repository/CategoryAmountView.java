package com.edward.finanzas_backend.repository;

import java.math.BigDecimal;
import java.util.UUID;

/** Projection of an amount aggregated per category. */
public interface CategoryAmountView {

    UUID getCategoryId();

    BigDecimal getSpent();
}
