package com.edward.finanzas_backend.service;

import com.edward.finanzas_backend.dto.request.CreateAccountRequest;
import com.edward.finanzas_backend.dto.request.UpdateAccountRequest;
import com.edward.finanzas_backend.exception.BusinessRuleException;
import com.edward.finanzas_backend.exception.ResourceNotFoundException;
import com.edward.finanzas_backend.model.Account;
import com.edward.finanzas_backend.repository.AccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class AccountService {

    private final AccountRepository accountRepository;

    public AccountService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    public List<Account> listByUser(UUID userId) {
        return accountRepository.findByUserIdOrderByCreatedAtAsc(userId);
    }

    public Account getById(UUID id, UUID userId) {
        return findOwnedOrThrow(id, userId);
    }

    public Account create(CreateAccountRequest request, UUID userId) {
        Account account = new Account();
        account.setUserId(userId);
        account.setName(request.name());
        account.setType(request.type());
        account.setBalance(BigDecimal.ZERO);
        account.setCurrency("CLP");
        account.setColor(request.color());
        account.setIcon(request.icon());
        account.setActive(true);
        return accountRepository.save(account);
    }

    public Account update(UUID id, UpdateAccountRequest request, UUID userId) {
        Account account = findOwnedOrThrow(id, userId);
        account.setName(request.name());
        account.setType(request.type());
        account.setColor(request.color());
        account.setIcon(request.icon());
        return accountRepository.save(account);
    }

    public Account toggleActive(UUID id, UUID userId) {
        Account account = findOwnedOrThrow(id, userId);
        account.setActive(!account.isActive());
        return accountRepository.save(account);
    }

    public void delete(UUID id, UUID userId) {
        Account account = findOwnedOrThrow(id, userId);

        if (accountRepository.hasTransactions(id)) {
            throw new BusinessRuleException(
                    "ACCOUNT_HAS_TRANSACTIONS",
                    "Cannot delete account with associated transactions. Deactivate it instead."
            );
        }

        accountRepository.delete(account);
    }

    // ── Used by TransactionService and TransactionMapper ──

    public void updateBalance(UUID accountId, BigDecimal amountDelta, UUID userId) {
        Account account = findOwnedOrThrow(accountId, userId);
        account.setBalance(account.getBalance().add(amountDelta));
        accountRepository.save(account);
    }

    public void validateOwnership(UUID accountId, UUID userId) {
        findOwnedOrThrow(accountId, userId);
    }

    public String getAccountName(UUID accountId) {
        return accountRepository.findById(accountId)
                .map(Account::getName)
                .orElseThrow(() -> new ResourceNotFoundException("Account", accountId));
    }

    private Account findOwnedOrThrow(UUID id, UUID userId) {
        return accountRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account", id));
    }
}
