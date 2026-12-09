package com.edward.finanzas_backend.mapper;

import com.edward.finanzas_backend.dto.response.BudgetResponse;
import com.edward.finanzas_backend.model.Budget;
import com.edward.finanzas_backend.model.Category;
import com.edward.finanzas_backend.model.enums.BudgetStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class BudgetMapper {

    public BudgetResponse toResponse(Budget budget, Category category, BigDecimal spent) {
        return new BudgetResponse(
                budget.getId(),
                budget.getCategoryId(),
                category.getName(),
                category.getIcon(),
                budget.getAmount(),
                spent,
                budget.getAmount().subtract(spent),
                budget.getAlertPercent(),
                BudgetStatus.of(budget.getAmount(), spent, budget.getAlertPercent()),
                budget.getMonth(),
                budget.getYear()
        );
    }
}
