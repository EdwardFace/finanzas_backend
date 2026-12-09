package com.edward.finanzas_backend.controller;

import com.edward.finanzas_backend.dto.request.BudgetFilterRequest;
import com.edward.finanzas_backend.dto.request.CreateBudgetRequest;
import com.edward.finanzas_backend.dto.request.UpdateBudgetRequest;
import com.edward.finanzas_backend.dto.response.BudgetListResponse;
import com.edward.finanzas_backend.dto.response.BudgetResponse;
import com.edward.finanzas_backend.service.BudgetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * REST controller for monthly budget endpoints.
 * <p>
 * All operations are scoped to the authenticated user resolved from the JWT
 * via {@code SecurityContextHolder}. The {@code userId} is never accepted
 * from the request body.
 */
@RestController
@RequestMapping("/budgets")
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping
    public ResponseEntity<BudgetListResponse> listBudgets(@Valid @ModelAttribute BudgetFilterRequest filter) {
        return ResponseEntity.ok(budgetService.list(getCurrentUserId(), filter));
    }

    @PostMapping
    public ResponseEntity<BudgetResponse> createBudget(@Valid @RequestBody CreateBudgetRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(budgetService.create(getCurrentUserId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<BudgetResponse> updateBudget(@PathVariable UUID id,
                                                       @Valid @RequestBody UpdateBudgetRequest request) {
        return ResponseEntity.ok(budgetService.update(getCurrentUserId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBudget(@PathVariable UUID id) {
        budgetService.delete(getCurrentUserId(), id);
        return ResponseEntity.noContent().build();
    }

    private UUID getCurrentUserId() {
        return UUID.fromString(SecurityContextHolder.getContext().getAuthentication().getName());
    }
}
