package com.edward.finanzas_backend.service;

import com.edward.finanzas_backend.dto.request.CreateTransactionRequest;
import com.edward.finanzas_backend.dto.request.TransactionFilterRequest;
import com.edward.finanzas_backend.model.enums.TransactionType;
import com.edward.finanzas_backend.exception.BusinessRuleException;
import com.edward.finanzas_backend.exception.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import com.edward.finanzas_backend.model.Transaction;
import com.edward.finanzas_backend.repository.TransactionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private AccountService accountService;

    @Mock
    private CategoryService categoryService;

    @InjectMocks
    private TransactionService service;

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final UUID DEST_ACCOUNT_ID = UUID.randomUUID();
    private static final UUID CATEGORY_ID = UUID.randomUUID();
    private static final UUID TRANSACTION_ID = UUID.randomUUID();
    private static final LocalDate TODAY = LocalDate.now();

    // --- helpers ---

    private CreateTransactionRequest incomeCommand() {
        return new CreateTransactionRequest(
                BigDecimal.valueOf(5000), TODAY, TransactionType.INCOME,
                ACCOUNT_ID, CATEGORY_ID, "Salary", "CLP", null);
    }

    private CreateTransactionRequest expenseCommand() {
        return new CreateTransactionRequest(
                BigDecimal.valueOf(2500), TODAY, TransactionType.EXPENSE,
                ACCOUNT_ID, CATEGORY_ID, "Groceries", "CLP", null);
    }

    private CreateTransactionRequest transferCommand() {
        return new CreateTransactionRequest(
                BigDecimal.valueOf(1000), TODAY, TransactionType.TRANSFER,
                ACCOUNT_ID, null, "Transfer to savings", "CLP", DEST_ACCOUNT_ID);
    }

    private Transaction transaction(UUID id, TransactionType type, UUID accountId,
                                    UUID catId, UUID destId, boolean isReversal) {
        Transaction t = new Transaction();
        t.setId(id);
        t.setUserId(USER_ID);
        t.setAccountId(accountId);
        t.setCategoryId(catId);
        t.setType(type);
        t.setAmount(BigDecimal.valueOf(1000));
        t.setCurrency("CLP");
        t.setDate(TODAY);
        t.setDescription("Test");
        t.setTransferToAccountId(destId);
        t.setReversal(isReversal);
        return t;
    }

    // ===============================================================
    // CREATE — INCOME
    // ===============================================================

    @Test
    @DisplayName("create valid income succeeds and updates balance +amount")
    void create_income_success() {
        var command = incomeCommand();

        doNothing().when(accountService).validateOwnership(ACCOUNT_ID, USER_ID);
        doNothing().when(categoryService).validateCategory(CATEGORY_ID, USER_ID, TransactionType.INCOME);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            t.setId(TRANSACTION_ID);
            return t;
        });
        doNothing().when(accountService).updateBalance(ACCOUNT_ID, command.amount(), USER_ID);

        Transaction result = service.create(command, USER_ID);

        assertNotNull(result);
        assertEquals(USER_ID, result.getUserId());
        verify(accountService).updateBalance(ACCOUNT_ID, command.amount(), USER_ID);
        verify(transactionRepository).save(any(Transaction.class));
    }

    @Test
    @DisplayName("create valid expense succeeds and updates balance -amount")
    void create_expense_success() {
        var command = expenseCommand();

        doNothing().when(accountService).validateOwnership(ACCOUNT_ID, USER_ID);
        doNothing().when(categoryService).validateCategory(CATEGORY_ID, USER_ID, TransactionType.EXPENSE);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            t.setId(TRANSACTION_ID);
            return t;
        });
        doNothing().when(accountService).updateBalance(eq(ACCOUNT_ID), eq(command.amount().negate()), eq(USER_ID));

        Transaction result = service.create(command, USER_ID);

        assertNotNull(result);
        verify(accountService).updateBalance(ACCOUNT_ID, command.amount().negate(), USER_ID);
    }

    @Test
    @DisplayName("create valid transfer succeeds and updates balances -src +dest")
    void create_transfer_success() {
        var command = transferCommand();

        doNothing().when(accountService).validateOwnership(ACCOUNT_ID, USER_ID);
        doNothing().when(accountService).validateOwnership(DEST_ACCOUNT_ID, USER_ID);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            t.setId(TRANSACTION_ID);
            return t;
        });
        doNothing().when(accountService).updateBalance(ACCOUNT_ID, command.amount().negate(), USER_ID);
        doNothing().when(accountService).updateBalance(DEST_ACCOUNT_ID, command.amount(), USER_ID);

        Transaction result = service.create(command, USER_ID);

        assertNotNull(result);
        verify(accountService).updateBalance(ACCOUNT_ID, command.amount().negate(), USER_ID);
        verify(accountService).updateBalance(DEST_ACCOUNT_ID, command.amount(), USER_ID);
        // category should NOT be validated for transfers
        verify(categoryService, never()).validateCategory(any(), any(), any());
    }

    // ===============================================================
    // CREATE — validation errors
    // ===============================================================

    @Test
    @DisplayName("create income/expense with null category throws VALIDATION_ERROR")
    void create_noCategory_throwsValidationError() {
        var command = new CreateTransactionRequest(
                BigDecimal.valueOf(5000), TODAY, TransactionType.INCOME,
                ACCOUNT_ID, null, "No category", "CLP", null);

        doNothing().when(accountService).validateOwnership(ACCOUNT_ID, USER_ID);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.create(command, USER_ID));

        assertEquals("VALIDATION_ERROR", ex.getErrorCode());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("create with category type mismatch throws INVALID_CATEGORY_TYPE")
    void create_invalidCategoryType_throwsException() {
        var command = incomeCommand();

        doNothing().when(accountService).validateOwnership(ACCOUNT_ID, USER_ID);
        doThrow(new BusinessRuleException("INVALID_CATEGORY_TYPE", "Category type mismatch"))
                .when(categoryService).validateCategory(CATEGORY_ID, USER_ID, TransactionType.INCOME);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.create(command, USER_ID));

        assertEquals("INVALID_CATEGORY_TYPE", ex.getErrorCode());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("create transfer with null destination throws VALIDATION_ERROR")
    void create_transfer_nullDestination_throwsValidationError() {
        var command = new CreateTransactionRequest(
                BigDecimal.valueOf(1000), TODAY, TransactionType.TRANSFER,
                ACCOUNT_ID, null, "Transfer", "CLP", null);

        doNothing().when(accountService).validateOwnership(ACCOUNT_ID, USER_ID);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.create(command, USER_ID));

        assertEquals("VALIDATION_ERROR", ex.getErrorCode());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("create transfer to same account throws SAME_ACCOUNT_TRANSFER")
    void create_transfer_sameAccount_throwsSameAccountTransfer() {
        var command = new CreateTransactionRequest(
                BigDecimal.valueOf(1000), TODAY, TransactionType.TRANSFER,
                ACCOUNT_ID, null, "Transfer", "CLP", ACCOUNT_ID);

        doNothing().when(accountService).validateOwnership(ACCOUNT_ID, USER_ID);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.create(command, USER_ID));

        assertEquals("SAME_ACCOUNT_TRANSFER", ex.getErrorCode());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("create transfer to account of another user throws ResourceNotFoundException")
    void create_transfer_foreignAccount_throwsNotFound() {
        var command = transferCommand();

        doNothing().when(accountService).validateOwnership(ACCOUNT_ID, USER_ID);
        doThrow(new ResourceNotFoundException("Account", DEST_ACCOUNT_ID))
                .when(accountService).validateOwnership(DEST_ACCOUNT_ID, USER_ID);

        assertThrows(ResourceNotFoundException.class,
                () -> service.create(command, USER_ID));

        verify(transactionRepository, never()).save(any());
    }

    // ===============================================================
    // LIST
    // ===============================================================

    @Test
    @DisplayName("list returns paginated results with filters")
    void list_withFilters_returnsPage() {
        var query = new TransactionFilterRequest(null, null, null, null, null, 0, 20);
        var transaction = transaction(TRANSACTION_ID, TransactionType.INCOME,
                ACCOUNT_ID, CATEGORY_ID, null, false);

        when(transactionRepository.findAllFiltered(eq(USER_ID), any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(transaction)));

        Page<Transaction> result = service.list(query, USER_ID);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals(1, result.getContent().size());
        verify(transactionRepository).findAllFiltered(eq(USER_ID), any(), any(), any(), any(), any(), eq(PageRequest.of(0, 20)));
    }

    @Test
    @DisplayName("list with empty result returns empty page")
    void list_empty_returnsEmptyPage() {
        var query = new TransactionFilterRequest(null, null, null, null, null, 0, 20);

        when(transactionRepository.findAllFiltered(eq(USER_ID), any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        Page<Transaction> result = service.list(query, USER_ID);

        assertNotNull(result);
        assertTrue(result.getContent().isEmpty());
    }

    // ===============================================================
    // GET BY ID
    // ===============================================================

    @Test
    @DisplayName("getById owner returns transaction")
    void getById_owner_returnsResponse() {
        var transaction = transaction(TRANSACTION_ID, TransactionType.INCOME,
                ACCOUNT_ID, CATEGORY_ID, null, false);

        when(transactionRepository.findById(TRANSACTION_ID)).thenReturn(Optional.of(transaction));

        Transaction result = service.getById(TRANSACTION_ID, USER_ID);

        assertNotNull(result);
        assertEquals(TRANSACTION_ID, result.getId());
    }

    @Test
    @DisplayName("getById not found throws ResourceNotFoundException")
    void getById_notFound_throwsResourceNotFoundException() {
        when(transactionRepository.findById(TRANSACTION_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.getById(TRANSACTION_ID, USER_ID));
    }

    @Test
    @DisplayName("getById another user throws ResourceNotFoundException (not 403)")
    void getById_foreignUser_throwsResourceNotFoundException() {
        var transaction = transaction(TRANSACTION_ID, TransactionType.INCOME,
                ACCOUNT_ID, CATEGORY_ID, null, false);

        when(transactionRepository.findById(TRANSACTION_ID)).thenReturn(Optional.of(transaction));

        UUID otherUserId = UUID.randomUUID();
        assertThrows(ResourceNotFoundException.class,
                () -> service.getById(TRANSACTION_ID, otherUserId));
    }

    // ===============================================================
    // REVERSE — INCOME
    // ===============================================================

    @Test
    @DisplayName("reverse income creates reversal and subtracts balance")
    void reverse_income_success() {
        var original = transaction(TRANSACTION_ID, TransactionType.INCOME,
                ACCOUNT_ID, CATEGORY_ID, null, false);
        original.setAmount(BigDecimal.valueOf(5000));

        when(transactionRepository.findById(TRANSACTION_ID)).thenReturn(Optional.of(original));
        when(transactionRepository.existsByReversedTransactionId(TRANSACTION_ID)).thenReturn(false);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });
        doNothing().when(accountService).updateBalance(ACCOUNT_ID,
                BigDecimal.valueOf(5000).negate(), USER_ID);

        Transaction result = service.reverse(TRANSACTION_ID, USER_ID);

        assertNotNull(result);
        // verify reversal subtracts amount from account
        verify(accountService).updateBalance(ACCOUNT_ID,
                BigDecimal.valueOf(5000).negate(), USER_ID);
    }

    // ===============================================================
    // REVERSE — EXPENSE
    // ===============================================================

    @Test
    @DisplayName("reverse expense creates reversal and adds balance")
    void reverse_expense_success() {
        var original = transaction(TRANSACTION_ID, TransactionType.EXPENSE,
                ACCOUNT_ID, CATEGORY_ID, null, false);
        original.setAmount(BigDecimal.valueOf(2500));

        when(transactionRepository.findById(TRANSACTION_ID)).thenReturn(Optional.of(original));
        when(transactionRepository.existsByReversedTransactionId(TRANSACTION_ID)).thenReturn(false);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });
        doNothing().when(accountService).updateBalance(eq(ACCOUNT_ID),
                eq(BigDecimal.valueOf(2500)), eq(USER_ID));

        Transaction result = service.reverse(TRANSACTION_ID, USER_ID);

        assertNotNull(result);
        // verify reversal adds amount to account
        verify(accountService).updateBalance(ACCOUNT_ID,
                BigDecimal.valueOf(2500), USER_ID);
    }

    // ===============================================================
    // REVERSE — TRANSFER
    // ===============================================================

    @Test
    @DisplayName("reverse transfer creates reversal and inverts both balances")
    void reverse_transfer_success() {
        var original = transaction(TRANSACTION_ID, TransactionType.TRANSFER,
                ACCOUNT_ID, null, DEST_ACCOUNT_ID, false);
        original.setAmount(BigDecimal.valueOf(1000));

        when(transactionRepository.findById(TRANSACTION_ID)).thenReturn(Optional.of(original));
        when(transactionRepository.existsByReversedTransactionId(TRANSACTION_ID)).thenReturn(false);
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });
        doNothing().when(accountService).updateBalance(eq(ACCOUNT_ID),
                eq(BigDecimal.valueOf(1000)), eq(USER_ID));
        doNothing().when(accountService).updateBalance(eq(DEST_ACCOUNT_ID),
                eq(BigDecimal.valueOf(1000).negate()), eq(USER_ID));

        Transaction result = service.reverse(TRANSACTION_ID, USER_ID);

        assertNotNull(result);
        // source account gets money back (+amount)
        verify(accountService).updateBalance(ACCOUNT_ID,
                BigDecimal.valueOf(1000), USER_ID);
        // destination account gets money removed (-amount)
        verify(accountService).updateBalance(DEST_ACCOUNT_ID,
                BigDecimal.valueOf(1000).negate(), USER_ID);
    }

    // ===============================================================
    // REVERSE — error cases
    // ===============================================================

    @Test
    @DisplayName("reverse already reversed throws TRANSACTION_ALREADY_REVERSED")
    void reverse_alreadyReversed_throwsException() {
        var original = transaction(TRANSACTION_ID, TransactionType.INCOME,
                ACCOUNT_ID, CATEGORY_ID, null, false);

        when(transactionRepository.findById(TRANSACTION_ID)).thenReturn(Optional.of(original));
        when(transactionRepository.existsByReversedTransactionId(TRANSACTION_ID)).thenReturn(true);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.reverse(TRANSACTION_ID, USER_ID));

        assertEquals("TRANSACTION_ALREADY_REVERSED", ex.getErrorCode());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("reverse not found throws ResourceNotFoundException")
    void reverse_notFound_throwsResourceNotFoundException() {
        when(transactionRepository.findById(TRANSACTION_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.reverse(TRANSACTION_ID, USER_ID));
    }

    @Test
    @DisplayName("reverse another user throws ResourceNotFoundException")
    void reverse_foreignUser_throwsResourceNotFoundException() {
        var original = transaction(TRANSACTION_ID, TransactionType.INCOME,
                ACCOUNT_ID, CATEGORY_ID, null, false);

        when(transactionRepository.findById(TRANSACTION_ID)).thenReturn(Optional.of(original));

        UUID otherUserId = UUID.randomUUID();
        assertThrows(ResourceNotFoundException.class,
                () -> service.reverse(TRANSACTION_ID, otherUserId));
    }
}