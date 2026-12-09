package com.example.banking.transaction.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.example.banking.account.exception.AccountAccessDeniedException;
import com.example.banking.account.exception.AccountNotActiveException;
import com.example.banking.account.model.Account;
import com.example.banking.account.model.AccountStatus;
import com.example.banking.account.model.AccountType;
import com.example.banking.account.service.AccountService;
import com.example.banking.account.service.AccountServiceImpl;
import com.example.banking.common.config.BankingProperties;
import com.example.banking.common.security.Caller;
import com.example.banking.common.security.Role;
import com.example.banking.transaction.exception.DailyLimitExceededException;
import com.example.banking.transaction.exception.InvalidAmountException;
import com.example.banking.transaction.exception.InvalidTransactionException;
import com.example.banking.transaction.exception.MinimumBalanceException;
import com.example.banking.transaction.model.Transaction;
import com.example.banking.transaction.model.TransactionStatus;
import com.example.banking.transaction.repository.TransactionRepository;

/**
 * Unit tests for the money rules in {@link TransactionServiceImpl}. Collaborators are Mockito
 * mocks, so no Spring context or database is involved and each test runs in milliseconds.
 */
class TransactionServiceImplTest {

    private static final Caller OWNER = new Caller("anita@example.com", "CUST0001", Role.CUSTOMER);
    private static final Caller STRANGER = new Caller("ravi@example.com", "CUST0002", Role.CUSTOMER);
    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-12-09T10:00:00Z"), ZoneId.of("Asia/Kolkata"));

    private AccountService accountService;
    private TransactionRepository transactionRepository;
    private TransactionServiceImpl service;

    @BeforeEach
    void setUp() {
        // Mock the concrete class so requireStatus can run its real code (an interface has none).
        accountService = mock(AccountServiceImpl.class);
        transactionRepository = mock(TransactionRepository.class);
        BankingProperties properties = new BankingProperties(
                new BigDecimal("100000.00"), new BigDecimal("50000.00"), 5);
        // A real recorder over the mocked repository: outside Spring its @Transactional settings do nothing.
        TransactionRecorder recorder = new TransactionRecorder(transactionRepository, FIXED_CLOCK);
        service = new TransactionServiceImpl(accountService, transactionRepository, recorder, properties, FIXED_CLOCK);

        when(transactionRepository.nextTransactionId()).thenReturn("TXN000001");
        when(transactionRepository.sumOutgoingSince(anyString(), any())).thenReturn(BigDecimal.ZERO);
        // The status check is real logic, so the real method runs on the mock.
        doCallRealMethod().when(accountService).requireStatus(any(), any());
        doCallRealMethod().when(accountService).requireOwner(any(), any());
    }

    @Test
    void initialDepositBelowTypeMinimumIsRefusedAndRecordedAsFailed() {
        Account pending = account("SB00000001", AccountType.CURRENT, "0.00", AccountStatus.PENDING_INITIAL_DEPOSIT);
        givenOwnedAccount(pending);

        assertThatThrownBy(() -> service.makeInitialDeposit(OWNER, "SB00000001", new BigDecimal("5000.00")))
                .isInstanceOf(InvalidAmountException.class)
                .hasMessageContaining("at least ₹10,000.00");

        assertThat(recordedTransaction().status()).isEqualTo(TransactionStatus.FAILED);
        verify(accountService, never()).updateBalanceAndStatus(anyString(), any(), any());
    }

    @Test
    void initialDepositAtTypeMinimumActivatesTheAccount() {
        givenOwnedAccount(account("SB00000001", AccountType.SAVINGS, "0.00", AccountStatus.PENDING_INITIAL_DEPOSIT));

        Transaction result = service.makeInitialDeposit(OWNER, "SB00000001", new BigDecimal("2000.00"));

        assertThat(result.status()).isEqualTo(TransactionStatus.SUCCESS);
        verify(accountService).updateBalanceAndStatus("SB00000001", new BigDecimal("2000.00"), AccountStatus.ACTIVE);
    }

    @Test
    void secondInitialDepositIsRefused() {
        givenOwnedAccount(account("SB00000001", AccountType.SAVINGS, "5000.00", AccountStatus.ACTIVE));

        assertThatThrownBy(() -> service.makeInitialDeposit(OWNER, "SB00000001", new BigDecimal("3000.00")))
                .isInstanceOf(AccountNotActiveException.class)
                .hasMessageContaining("already active");
    }

    @Test
    void withdrawalThatBreaksMinimumBalanceIsRefused() {
        givenOwnedAccount(account("SB00000001", AccountType.SAVINGS, "5000.00", AccountStatus.ACTIVE));

        assertThatThrownBy(() -> service.withdraw(OWNER, "SB00000001", new BigDecimal("3500.00")))
                .isInstanceOf(MinimumBalanceException.class)
                .hasMessageContaining("at most ₹3,000.00");

        assertThat(recordedTransaction().status()).isEqualTo(TransactionStatus.FAILED);
        verify(accountService, never()).updateBalance(anyString(), any());
    }

    @Test
    void withdrawalDownToExactlyTheMinimumIsAllowed() {
        givenOwnedAccount(account("SB00000001", AccountType.SAVINGS, "5000.00", AccountStatus.ACTIVE));

        service.withdraw(OWNER, "SB00000001", new BigDecimal("3000.00"));

        verify(accountService).updateBalance("SB00000001", new BigDecimal("2000.00"));
    }

    @Test
    void withdrawalOverTheDailyLimitIsRefused() {
        givenOwnedAccount(account("SB00000001", AccountType.SAVINGS, "90000.00", AccountStatus.ACTIVE));
        when(transactionRepository.sumOutgoingSince(eq("SB00000001"), eq(LocalDateTime.parse("2026-12-09T00:00"))))
                .thenReturn(new BigDecimal("45000.00"));

        assertThatThrownBy(() -> service.withdraw(OWNER, "SB00000001", new BigDecimal("6000.00")))
                .isInstanceOf(DailyLimitExceededException.class)
                .hasMessageContaining("at most ₹5,000.00 more today");
    }

    @Test
    void withdrawalFromFrozenAccountIsRefused() {
        givenOwnedAccount(account("SB00000001", AccountType.SAVINGS, "9000.00", AccountStatus.FROZEN));

        assertThatThrownBy(() -> service.withdraw(OWNER, "SB00000001", new BigDecimal("100.00")))
                .isInstanceOf(AccountNotActiveException.class)
                .hasMessageContaining("frozen");
    }

    @Test
    void amountAboveThePerTransactionLimitIsRefused() {
        givenOwnedAccount(account("SB00000001", AccountType.SAVINGS, "5000.00", AccountStatus.ACTIVE));

        assertThatThrownBy(() -> service.deposit(OWNER, "SB00000001", new BigDecimal("100000.01")))
                .isInstanceOf(InvalidAmountException.class);
    }

    @Test
    void transferToTheSameAccountIsRefusedBeforeAnyLookup() {
        assertThatThrownBy(() -> service.transfer(OWNER, "SB00000001", "SB00000001", new BigDecimal("10.00")))
                .isInstanceOf(InvalidTransactionException.class);
        verify(accountService, never()).lockAccount(anyString());
    }

    @Test
    void transferMovesMoneyBetweenAccounts() {
        givenOwnedAccount(account("SB00000001", AccountType.SAVINGS, "9000.00", AccountStatus.ACTIVE));
        when(accountService.lockAccount("SB00000002"))
                .thenReturn(account("SB00000002", AccountType.SAVINGS, "3000.00", AccountStatus.ACTIVE));

        service.transfer(OWNER, "SB00000001", "SB00000002", new BigDecimal("1000.00"));

        verify(accountService).updateBalance("SB00000001", new BigDecimal("8000.00"));
        verify(accountService).updateBalance("SB00000002", new BigDecimal("4000.00"));
    }

    @Test
    void someoneElsesAccountCannotBeUsedAndNothingIsRecorded() {
        // The account service refuses a caller who is not the owner; the money logic must not run.
        when(accountService.lockOwnedAccount(STRANGER, "SB00000001"))
                .thenThrow(new AccountAccessDeniedException("SB00000001"));

        assertThatThrownBy(() -> service.withdraw(STRANGER, "SB00000001", new BigDecimal("100.00")))
                .isInstanceOf(AccountAccessDeniedException.class);
        verify(transactionRepository, never()).insert(any());
    }

    private void givenOwnedAccount(Account account) {
        when(accountService.lockOwnedAccount(OWNER, account.accountNumber())).thenReturn(account);
        when(accountService.lockAccount(account.accountNumber())).thenReturn(account);
    }

    private Transaction recordedTransaction() {
        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).insert(captor.capture());
        return captor.getValue();
    }

    private static Account account(String number, AccountType type, String balance, AccountStatus status) {
        LocalDateTime now = LocalDateTime.now(FIXED_CLOCK);
        return new Account(number, OWNER.customerId(), type, new BigDecimal(balance), status, now, now);
    }
}
