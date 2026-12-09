package com.edward.finanzas_backend.mapper;

import com.edward.finanzas_backend.dto.response.TransactionResponse;
import com.edward.finanzas_backend.model.Transaction;
import com.edward.finanzas_backend.service.AccountService;
import com.edward.finanzas_backend.service.CategoryService;
import org.springframework.stereotype.Component;

/**
 * Converts a {@link Transaction} entity to {@link TransactionResponse},
 * resolving account and category display names through their services.
 */
@Component
public class TransactionMapper {

    private final AccountService accountService;
    private final CategoryService categoryService;

    public TransactionMapper(AccountService accountService,
                             CategoryService categoryService) {
        this.accountService = accountService;
        this.categoryService = categoryService;
    }

    /**
     * Maps a transaction to its response DTO, resolving the account name and
     * category name from their respective services.
     * <p>
     * For transfers ({@code type = TRANSFER}) the {@code categoryId} may be
     * {@code null}; in that case {@code categoryName} is also {@code null}.
     */
    public TransactionResponse toResponse(Transaction transaction) {
        String accountName = accountService.getAccountName(transaction.getAccountId());
        String categoryName = transaction.getCategoryId() != null
                ? categoryService.getCategoryName(transaction.getCategoryId())
                : null;

        return new TransactionResponse(
                transaction.getId(),
                transaction.getUserId(),
                transaction.getAccountId(),
                accountName,
                transaction.getCategoryId(),
                categoryName,
                transaction.getType(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getDate(),
                transaction.getDescription(),
                transaction.getReceiptUrl(),
                transaction.getTransferToAccountId(),
                transaction.isReversal(),
                transaction.getReversedTransactionId(),
                transaction.getCreatedAt()
        );
    }
}
