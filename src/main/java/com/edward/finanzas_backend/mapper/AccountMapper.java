package com.edward.finanzas_backend.mapper;

import com.edward.finanzas_backend.dto.response.AccountResponse;
import com.edward.finanzas_backend.dto.response.AccountSummary;
import com.edward.finanzas_backend.model.Account;
import org.springframework.stereotype.Component;

@Component
public class AccountMapper {

    public AccountResponse toResponse(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getName(),
                account.getType(),
                account.getBalance(),
                account.getCurrency(),
                account.getColor(),
                account.getIcon(),
                account.isActive(),
                account.getCreatedAt(),
                account.getUpdatedAt()
        );
    }

    public AccountSummary toSummary(Account account) {
        return new AccountSummary(
                account.getId(),
                account.getName(),
                account.getType(),
                account.getBalance(),
                account.getCurrency(),
                account.isActive(),
                account.getColor(),
                account.getIcon()
        );
    }
}
