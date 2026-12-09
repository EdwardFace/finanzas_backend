package com.edward.finanzas_backend.service;

import com.edward.finanzas_backend.model.enums.BudgetStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BudgetStatusTest {

    private static BudgetStatus status(String amount, String spent, int alertPercent) {
        return BudgetStatus.of(new BigDecimal(amount), new BigDecimal(spent), alertPercent);
    }

    @Test
    void belowThreshold_isActive() {
        assertEquals(BudgetStatus.ACTIVE, status("100000", "79999.99", 80));
    }

    @Test
    void exactThreshold_isAlerted() {
        assertEquals(BudgetStatus.ALERTED, status("100000", "80000", 80));
    }

    @Test
    void justBelowLimit_isAlerted() {
        assertEquals(BudgetStatus.ALERTED, status("100000", "99999.99", 80));
    }

    @Test
    void exactLimit_isExceeded() {
        assertEquals(BudgetStatus.EXCEEDED, status("100000", "100000", 80));
    }

    @Test
    void aboveLimit_isExceeded() {
        assertEquals(BudgetStatus.EXCEEDED, status("100000", "100000.01", 80));
    }

    @Test
    void alertPercent100_hasNoAlertedState() {
        assertEquals(BudgetStatus.ACTIVE, status("100000", "99999.99", 100));
        assertEquals(BudgetStatus.EXCEEDED, status("100000", "100000", 100));
    }

    @Test
    void decimalThreshold_isExact() {
        // threshold = 333.33 * 33 / 100 = 109.9989
        assertEquals(BudgetStatus.ACTIVE, status("333.33", "109.99", 33));
        assertEquals(BudgetStatus.ALERTED, status("333.33", "110.00", 33));
    }

    @Test
    void zeroOrNegativeSpent_isActive() {
        assertEquals(BudgetStatus.ACTIVE, status("100000", "0", 80));
        assertEquals(BudgetStatus.ACTIVE, status("100000", "-500", 80));
    }

    @Test
    void differentScales_areComparedByValue() {
        assertEquals(BudgetStatus.EXCEEDED, status("100000.00", "100000", 80));
        assertEquals(BudgetStatus.ALERTED, status("100000", "80000.000", 80));
    }
}
