package com.edward.finanzas_backend.controller;

import com.edward.finanzas_backend.dto.request.CreateAccountRequest;
import com.edward.finanzas_backend.dto.request.UpdateAccountRequest;
import com.edward.finanzas_backend.dto.response.AccountResponse;
import com.edward.finanzas_backend.mapper.AccountMapper;
import com.edward.finanzas_backend.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(value = "/accounts")
public class AccountController {

    private final AccountService accountService;
    private final AccountMapper accountMapper;

    public AccountController(AccountService accountService, AccountMapper accountMapper) {
        this.accountService = accountService;
        this.accountMapper = accountMapper;
    }

    @GetMapping
    public ResponseEntity<List<AccountResponse>> listAccounts() {
        UUID userId = getCurrentUserId();
        return ResponseEntity.ok(accountService.listByUser(userId)
                .stream().map(accountMapper::toResponse).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<AccountResponse> getAccount(@PathVariable UUID id) {
        UUID userId = getCurrentUserId();
        return ResponseEntity.ok(accountMapper.toResponse(accountService.getById(id, userId)));
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(@Valid @RequestBody CreateAccountRequest request) {
        UUID userId = getCurrentUserId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(accountMapper.toResponse(accountService.create(request, userId)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AccountResponse> updateAccount(@PathVariable UUID id,
                                                         @Valid @RequestBody UpdateAccountRequest request) {
        UUID userId = getCurrentUserId();
        return ResponseEntity.ok(accountMapper.toResponse(accountService.update(id, request, userId)));
    }

    @PatchMapping("/{id}/toggle")
    public ResponseEntity<AccountResponse> toggleAccount(@PathVariable UUID id) {
        UUID userId = getCurrentUserId();
        return ResponseEntity.ok(accountMapper.toResponse(accountService.toggleActive(id, userId)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAccount(@PathVariable UUID id) {
        UUID userId = getCurrentUserId();
        accountService.delete(id, userId);
        return ResponseEntity.noContent().build();
    }

    private UUID getCurrentUserId() {
        return UUID.fromString(SecurityContextHolder.getContext().getAuthentication().getName());
    }
}
