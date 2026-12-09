package com.edward.finanzas_backend.repository;

import com.edward.finanzas_backend.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AccountRepository extends JpaRepository<Account, UUID> {

    List<Account> findByUserIdOrderByCreatedAtAsc(UUID userId);

    Optional<Account> findByIdAndUserId(UUID id, UUID userId);

    @Query(value = "SELECT COUNT(*) > 0 FROM transactions "
            + "WHERE account_id = :accountId OR transfer_to_account_id = :accountId", nativeQuery = true)
    boolean hasTransactions(@Param("accountId") UUID accountId);
}
