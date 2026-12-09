package com.edward.finanzas_backend.controller;

import com.edward.finanzas_backend.dto.request.CreateTransactionRequest;
import com.edward.finanzas_backend.dto.request.TransactionFilterRequest;
import com.edward.finanzas_backend.dto.response.TransactionResponse;
import com.edward.finanzas_backend.mapper.TransactionMapper;
import com.edward.finanzas_backend.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * REST controller for transaction endpoints.
 * <p>
 * All operations are scoped to the authenticated user resolved from the JWT
 * via {@code SecurityContextHolder}. The {@code userId} is never accepted
 * from the request body.
 */
@RestController
@RequestMapping("/transactions")
public class TransactionController {

    private final TransactionService transactionService;
    private final TransactionMapper transactionMapper;

    public TransactionController(TransactionService transactionService,
                                 TransactionMapper transactionMapper) {
        this.transactionService = transactionService;
        this.transactionMapper = transactionMapper;
    }

    /**
     * Creates a new transaction and updates affected account balances
     * atomically.
     *
     * @param request validated creation payload
     * @return {@code 201 Created} with the persisted transaction
     */
    @PostMapping
    public ResponseEntity<TransactionResponse> createTransaction(
            @Valid @RequestBody CreateTransactionRequest request) {
        UUID userId = getCurrentUserId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionMapper.toResponse(transactionService.create(request, userId)));
    }

    /**
     * Lists transactions for the authenticated user with pagination and
     * optional filters (date range, account, category, type).
     *
     * @param filter pagination and filter parameters (query string bound)
     * @return {@code 200 OK} with a page of transaction responses
     */
    @GetMapping
    public ResponseEntity<Page<TransactionResponse>> listTransactions(TransactionFilterRequest filter) {
        UUID userId = getCurrentUserId();
        return ResponseEntity.ok(transactionService.list(filter, userId).map(transactionMapper::toResponse));
    }

    /**
     * Retrieves a single transaction by ID.
     * <p>
     * Returns {@code 404 Not Found} if the transaction does not exist or
     * belongs to a different user.
     *
     * @param id the transaction ID
     * @return {@code 200 OK} with the transaction response
     */
    @GetMapping("/{id}")
    public ResponseEntity<TransactionResponse> getTransaction(@PathVariable UUID id) {
        UUID userId = getCurrentUserId();
        return ResponseEntity.ok(transactionMapper.toResponse(transactionService.getById(id, userId)));
    }

    /**
     * Reverses (logically deletes) a transaction by creating an immutable
     * contra-entry. The original transaction is never physically removed.
     *
     * @param id the original transaction ID to reverse
     * @return {@code 200 OK} with the reversal transaction response
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<TransactionResponse> reverseTransaction(@PathVariable UUID id) {
        UUID userId = getCurrentUserId();
        return ResponseEntity.ok(transactionMapper.toResponse(transactionService.reverse(id, userId)));
    }

    private UUID getCurrentUserId() {
        return UUID.fromString(SecurityContextHolder.getContext().getAuthentication().getName());
    }
}
