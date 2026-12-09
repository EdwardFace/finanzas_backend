package com.edward.finanzas_backend.repository;

import com.edward.finanzas_backend.model.Category;
import com.edward.finanzas_backend.model.enums.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CategoryRepository extends JpaRepository<Category, UUID> {

    List<Category> findByUserIdAndType(UUID userId, TransactionType type);

    List<Category> findByUserId(UUID userId);

    List<Category> findByUserIdIsNullAndIsDefaultTrue();

    List<Category> findByUserIdIsNullAndIsDefaultTrueAndType(TransactionType type);

    Optional<Category> findByIdAndUserId(UUID id, UUID userId);

    Optional<Category> findByIdAndIsDefaultTrue(UUID id);

    boolean existsByNameIgnoreCaseAndTypeAndUserId(String name, TransactionType type, UUID userId);

    @Query(value = "SELECT COUNT(*) > 0 FROM transactions WHERE category_id = :categoryId", nativeQuery = true)
    boolean hasTransactions(@Param("categoryId") UUID categoryId);

    @Query(value = "SELECT COUNT(*) > 0 FROM budgets WHERE category_id = :categoryId", nativeQuery = true)
    boolean hasBudgets(@Param("categoryId") UUID categoryId);
}
