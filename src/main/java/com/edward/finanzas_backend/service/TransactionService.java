package com.edward.finanzas_backend.service;

import com.edward.finanzas_backend.dto.request.CreateTransactionRequest;
import com.edward.finanzas_backend.dto.request.TransactionFilterRequest;
import com.edward.finanzas_backend.exception.BusinessRuleException;
import com.edward.finanzas_backend.exception.ResourceNotFoundException;
import com.edward.finanzas_backend.model.Transaction;
import com.edward.finanzas_backend.model.enums.TransactionType;
import com.edward.finanzas_backend.repository.CategoryAmountView;
import com.edward.finanzas_backend.repository.TransactionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Core business logic for transaction management.
 * <p>
 * All write operations are executed within a single {@code @Transactional}
 * boundary to guarantee atomicity of transaction persistence and balance updates.
 */
@Service
@Transactional
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountService accountService;
    private final CategoryService categoryService;

    public TransactionService(TransactionRepository transactionRepository,
                              AccountService accountService,
                              CategoryService categoryService) {
        this.transactionRepository = transactionRepository;
        this.accountService = accountService;
        this.categoryService = categoryService;
    }

    /**
     * Creates a new transaction and updates the affected account balances
     * synchronously within the same transaction.
     *
     * <h3>Balance rules</h3>
     * <ul>
     *   <li>{@code INCOME}: adds the amount to the account balance</li>
     *   <li>{@code EXPENSE}: subtracts the amount from the account balance</li>
     *   <li>{@code TRANSFER}: subtracts from the source account and adds to the
     *       destination account (single-row model)</li>
     * </ul>
     */
    public Transaction create(CreateTransactionRequest request, UUID userId) {
        // 1. Validate account ownership
        accountService.validateOwnership(request.accountId(), userId);

        // 2. Type-specific validations
        if (request.type() == TransactionType.TRANSFER) {
            if (request.transferToAccountId() == null) {
                throw new BusinessRuleException(
                        "VALIDATION_ERROR",
                        "Transfer requires a destination account."
                );
            }
            if (request.accountId().equals(request.transferToAccountId())) {
                throw new BusinessRuleException(
                        "SAME_ACCOUNT_TRANSFER",
                        "Source and destination accounts must be different."
                );
            }
            accountService.validateOwnership(request.transferToAccountId(), userId);
        } else {
            // INCOME or EXPENSE requires a category
            if (request.categoryId() == null) {
                throw new BusinessRuleException(
                        "VALIDATION_ERROR",
                        "Category is required for " + request.type() + " transactions."
                );
            }
            categoryService.validateCategory(request.categoryId(), userId, request.type());
        }

        // 3. Build and persist transaction
        Transaction transaction = buildTransaction(request, userId);
        Transaction saved = transactionRepository.save(transaction);

        // 4. Update account balances
        updateBalancesForCreated(request, userId);

        return saved;
    }

    /**
     * Returns a paginated, filtered list of transactions for the given user.
     */
    @Transactional(readOnly = true)
    public Page<Transaction> list(TransactionFilterRequest filter, UUID userId) {
        return transactionRepository.findAllFiltered(
                userId,
                filter.from(),
                filter.to(),
                filter.accountId(),
                filter.categoryId(),
                filter.type(),
                PageRequest.of(filter.page(), filter.size())
        );
    }

    /**
     * Net {@code EXPENSE} amount per category for a calendar month (first to last day, inclusive).
     * Reversals subtract; transfers and income are excluded; currencies are summed without conversion.
     * Categories without transactions are absent from the result.
     */
    @Transactional(readOnly = true)
    public Map<UUID, BigDecimal> sumNetExpensesByCategory(UUID userId, Collection<UUID> categoryIds,
                                                          int month, int year) {
        if (categoryIds.isEmpty()) {
            return Map.of();
        }
        YearMonth period = YearMonth.of(year, month);
        LocalDate from = period.atDay(1);
        LocalDate to = period.atEndOfMonth();

        Map<UUID, BigDecimal> result = new HashMap<>();
        for (CategoryAmountView row : transactionRepository.sumNetAmountByCategory(
                userId, TransactionType.EXPENSE, categoryIds, from, to)) {
            result.put(row.getCategoryId(), row.getSpent());
        }
        return result;
    }

    /**
     * Retrieves a single transaction by ID, ensuring it belongs to the
     * authenticated user. Both non-existent and foreign transactions return
     * {@code 404} to avoid leaking resource existence.
     */
    @Transactional(readOnly = true)
    public Transaction getById(UUID id, UUID userId) {
        return findOwnedOrThrow(id, userId);
    }

    /**
     * Reverses a transaction by creating an immutable contra-entry
     * ({@code isReversal = true}) that inverts the original balance impact.
     * <p>
     * The original transaction is never physically deleted; instead a new row
     * is created with {@code reversedTransactionId} pointing to the original.
     */
    public Transaction reverse(UUID id, UUID userId) {
        Transaction original = findOwnedOrThrow(id, userId);

        if (transactionRepository.existsByReversedTransactionId(id)) {
            throw new BusinessRuleException(
                    "TRANSACTION_ALREADY_REVERSED",
                    "Transaction " + id + " has already been reversed."
            );
        }

        Transaction reversal = buildReversalTransaction(original);
        Transaction savedReversal = transactionRepository.save(reversal);

        updateBalancesForReversal(original, userId);

        return savedReversal;
    }

    // ── Private helpers ──

    private Transaction buildTransaction(CreateTransactionRequest request, UUID userId) {
        Transaction transaction = new Transaction();
        transaction.setUserId(userId);
        transaction.setAccountId(request.accountId());
        transaction.setCategoryId(request.categoryId());
        transaction.setType(request.type());
        transaction.setAmount(request.amount());
        transaction.setCurrency(request.currency() != null ? request.currency() : "CLP");
        transaction.setDate(request.date());
        transaction.setDescription(request.description());
        transaction.setTransferToAccountId(request.transferToAccountId());
        return transaction;
    }

    private void updateBalancesForCreated(CreateTransactionRequest request, UUID userId) {
        switch (request.type()) {
            case INCOME ->
                    accountService.updateBalance(
                            request.accountId(), request.amount(), userId);
            case EXPENSE ->
                    accountService.updateBalance(
                            request.accountId(), request.amount().negate(), userId);
            case TRANSFER -> {
                accountService.updateBalance(
                        request.accountId(), request.amount().negate(), userId);
                accountService.updateBalance(
                        request.transferToAccountId(), request.amount(), userId);
            }
        }
    }

    private Transaction buildReversalTransaction(Transaction original) {
        Transaction reversal = new Transaction();
        reversal.setUserId(original.getUserId());
        reversal.setAccountId(original.getAccountId());
        reversal.setCategoryId(original.getCategoryId());
        reversal.setType(original.getType());
        reversal.setAmount(original.getAmount());
        reversal.setCurrency(original.getCurrency());
        reversal.setDate(original.getDate());
        reversal.setDescription("Reversal of transaction " + original.getId());
        reversal.setTransferToAccountId(original.getTransferToAccountId());
        reversal.setReversal(true);
        reversal.setReversedTransactionId(original.getId());
        return reversal;
    }

    private void updateBalancesForReversal(Transaction original, UUID userId) {
        switch (original.getType()) {
            case INCOME ->
                    accountService.updateBalance(
                            original.getAccountId(), original.getAmount().negate(), userId);
            case EXPENSE ->
                    accountService.updateBalance(
                            original.getAccountId(), original.getAmount(), userId);
            case TRANSFER -> {
                accountService.updateBalance(
                        original.getAccountId(), original.getAmount(), userId);
                accountService.updateBalance(
                        original.getTransferToAccountId(),
                        original.getAmount().negate(),
                        userId);
            }
        }
    }

    private Transaction findOwnedOrThrow(UUID id, UUID userId) {
        Transaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction", id));

        if (!transaction.getUserId().equals(userId)) {
            throw new ResourceNotFoundException("Transaction", id);
        }
        return transaction;
    }
}
