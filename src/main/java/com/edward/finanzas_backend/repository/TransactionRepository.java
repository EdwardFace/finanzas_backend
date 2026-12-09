package com.edward.finanzas_backend.repository;

import com.edward.finanzas_backend.model.Transaction;
import com.edward.finanzas_backend.model.enums.TransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    /**
     * Paginated query with optional filters. All filter parameters are nullable;
     * a {@code null} value means the filter is not applied.
     * <p>
     * The {@code accountId} filter matches transactions where the account is
     * either the source ({@code accountId}) or the transfer destination
     * ({@code transferToAccountId}).
     * <p>
     * Results are ordered by {@code date DESC}, then {@code createdAt DESC}
     * for stable ordering.
     */
    @Query("""
        SELECT t FROM Transaction t
        WHERE t.userId = :userId
          AND (:from IS NULL OR t.date >= :from)
          AND (:to IS NULL OR t.date <= :to)
          AND (:accountId IS NULL
               OR t.accountId = :accountId
               OR t.transferToAccountId = :accountId)
          AND (:categoryId IS NULL OR t.categoryId = :categoryId)
          AND (:type IS NULL OR t.type = :type)
        ORDER BY t.date DESC, t.createdAt DESC
    """)
    Page<Transaction> findAllFiltered(
            @Param("userId") UUID userId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            @Param("accountId") UUID accountId,
            @Param("categoryId") UUID categoryId,
            @Param("type") TransactionType type,
            Pageable pageable
    );

    /**
     * Checks whether a reversal already exists for the given transaction.
     *
     * @param transactionId the original transaction ID to check
     * @return {@code true} if a row with {@code reversed_transaction_id = transactionId} exists
     */
    boolean existsByReversedTransactionId(UUID transactionId);

    /**
     * Net amount per category for the given transaction type and date range (inclusive).
     * Reversal rows subtract, so an original and its reversal cancel out.
     */
    @Query("""
        SELECT t.categoryId AS categoryId,
               SUM(CASE WHEN t.isReversal = true THEN -t.amount ELSE t.amount END) AS spent
        FROM Transaction t
        WHERE t.userId = :userId AND t.type = :type
          AND t.categoryId IN :categoryIds
          AND t.date BETWEEN :from AND :to
        GROUP BY t.categoryId
    """)
    List<CategoryAmountView> sumNetAmountByCategory(
            @Param("userId") UUID userId,
            @Param("type") TransactionType type,
            @Param("categoryIds") Collection<UUID> categoryIds,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to
    );
}
