package com.example.banking.transaction.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.banking.account.model.Account;
import com.example.banking.account.model.AccountStatus;
import com.example.banking.account.service.AccountService;
import com.example.banking.common.config.BankingProperties;
import com.example.banking.common.exception.BankingException;
import com.example.banking.common.logging.AuditLog;
import com.example.banking.common.security.Caller;
import com.example.banking.common.util.Money;
import com.example.banking.transaction.exception.DailyLimitExceededException;
import com.example.banking.transaction.exception.InvalidAmountException;
import com.example.banking.transaction.exception.InvalidTransactionException;
import com.example.banking.transaction.exception.MinimumBalanceException;
import com.example.banking.transaction.model.Transaction;
import com.example.banking.transaction.model.TransactionType;
import com.example.banking.transaction.repository.TransactionRepository;

/**
 * Default {@link TransactionService}.
 * <p>
 * <b>Transaction management.</b> Every money movement is one {@code @Transactional} method:
 * Spring opens a database transaction before the method, commits it when the method returns and
 * rolls it back if a {@link RuntimeException} escapes. So a transfer's debit, credit and log entry
 * are saved together or not at all; a crash between the debit and the credit cannot lose money.
 * <p>
 * <b>Locking.</b> Accounts are read with {@code SELECT ... FOR UPDATE}. The row lock lasts until
 * commit, so two withdrawals from the same account run one after the other and the second one
 * sees the balance the first one left.
 * <p>
 * Each movement follows the same shape: lock the account(s) and check ownership, then run the
 * rule checks and the balance update inside {@link #attempt}, which records the outcome.
 */
@Service
public class TransactionServiceImpl implements TransactionService {

    private final AccountService accountService;
    private final TransactionRepository transactionRepository;
    private final TransactionRecorder recorder;
    private final BankingProperties properties;
    private final Clock clock;

    /**
     * @param accountService        account locking, state checks and balance updates
     * @param transactionRepository the transaction log, for history and the daily total
     * @param recorder              writes log entries with the right transaction propagation
     * @param properties            bank-wide limits
     * @param clock                 source of "today" for the daily limit
     */
    public TransactionServiceImpl(AccountService accountService, TransactionRepository transactionRepository,
                                  TransactionRecorder recorder, BankingProperties properties, Clock clock) {
        this.accountService = accountService;
        this.transactionRepository = transactionRepository;
        this.recorder = recorder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Transaction makeInitialDeposit(Caller caller, String accountNumber, BigDecimal amount) {
        Account account = accountService.lockOwnedAccount(caller, accountNumber);
        return attempt(TransactionType.INITIAL_DEPOSIT, null, accountNumber, amount, () -> {
            accountService.requireStatus(account, AccountStatus.PENDING_INITIAL_DEPOSIT);
            validateAmount(amount);
            if (amount.compareTo(account.minimumBalance()) < 0) {
                throw new InvalidAmountException("The initial deposit must be at least "
                        + Money.format(account.minimumBalance()) + " for a " + account.accountType()
                        + " account.");
            }
            accountService.updateBalanceAndStatus(accountNumber, amount, AccountStatus.ACTIVE);
        });
    }

    @Override
    @Transactional
    public Transaction deposit(Caller caller, String accountNumber, BigDecimal amount) {
        Account account = accountService.lockOwnedAccount(caller, accountNumber);
        return attempt(TransactionType.DEPOSIT, null, accountNumber, amount, () -> {
            accountService.requireStatus(account, AccountStatus.ACTIVE);
            validateAmount(amount);
            accountService.updateBalance(accountNumber, account.balance().add(amount));
        });
    }

    @Override
    @Transactional
    public Transaction withdraw(Caller caller, String accountNumber, BigDecimal amount) {
        Account account = accountService.lockOwnedAccount(caller, accountNumber);
        return attempt(TransactionType.WITHDRAWAL, accountNumber, null, amount, () -> {
            checkDebit(account, amount);
            accountService.updateBalance(accountNumber, account.balance().subtract(amount));
        });
    }

    @Override
    @Transactional
    public Transaction transfer(Caller caller, String fromAccountNumber, String toAccountNumber, BigDecimal amount) {
        if (fromAccountNumber.equals(toAccountNumber)) {
            throw new InvalidTransactionException("Source and destination accounts must be different.");
        }

        // Lock both rows in a fixed (alphabetical) order. If transfer A->B locked A first while a
        // transfer B->A locked B first, each would wait for the other forever: a deadlock. With a
        // fixed order, both try the same row first, so one simply waits for the other to finish.
        boolean sourceFirst = fromAccountNumber.compareTo(toAccountNumber) < 0;
        Account firstLocked = accountService.lockAccount(sourceFirst ? fromAccountNumber : toAccountNumber);
        Account secondLocked = accountService.lockAccount(sourceFirst ? toAccountNumber : fromAccountNumber);
        Account source = sourceFirst ? firstLocked : secondLocked;
        Account destination = sourceFirst ? secondLocked : firstLocked;
        accountService.requireOwner(caller, source);

        return attempt(TransactionType.TRANSFER, fromAccountNumber, toAccountNumber, amount, () -> {
            checkDebit(source, amount);
            accountService.requireStatus(destination, AccountStatus.ACTIVE);
            accountService.updateBalance(fromAccountNumber, source.balance().subtract(amount));
            accountService.updateBalance(toAccountNumber, destination.balance().add(amount));
        });
    }

    @Override
    @Transactional
    public Account closeAccount(Caller caller, String accountNumber) {
        Account account = accountService.lockOwnedAccount(caller, accountNumber);
        if (account.status() == AccountStatus.PENDING_INITIAL_DEPOSIT) {
            accountService.updateBalanceAndStatus(accountNumber, account.balance(), AccountStatus.CLOSED);
        } else {
            accountService.requireStatus(account, AccountStatus.ACTIVE);
            accountService.updateBalanceAndStatus(accountNumber, BigDecimal.ZERO.setScale(2), AccountStatus.CLOSED);
            recorder.recordSuccess(TransactionType.CLOSURE_PAYOUT, accountNumber, null, account.balance());
        }
        AuditLog.info("ACCOUNT_CLOSED account={} payout={}", accountNumber, account.balance());
        return accountService.getAccount(accountNumber);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Transaction> getHistory(Caller caller, String accountNumber) {
        accountService.viewAccount(caller, accountNumber);
        return transactionRepository.findByAccount(accountNumber);
    }

    // ---------------------------------------------------------------------------------------
    // Shared helpers: each rule is written once and reused by every operation that needs it.
    // ---------------------------------------------------------------------------------------

    /**
     * Runs the rule checks and balance update of one money movement and records the outcome.
     * On success the entry joins the current transaction. If a business rule refuses the movement,
     * the failure is recorded in a separate transaction (it must survive the rollback) and the
     * exception is re-thrown, which makes Spring roll back the movement's transaction.
     */
    private Transaction attempt(TransactionType type, String from, String to, BigDecimal amount, Runnable movement) {
        requirePositive(amount);
        try {
            movement.run();
        } catch (BankingException ex) {
            recorder.recordFailure(type, from, to, amount, ex.getMessage());
            throw ex;
        }
        return recorder.recordSuccess(type, from, to, amount);
    }

    /** All rules that apply whenever money leaves an account (withdrawal and transfer). */
    private void checkDebit(Account account, BigDecimal amount) {
        accountService.requireStatus(account, AccountStatus.ACTIVE);
        validateAmount(amount);
        ensureWithinDailyLimit(account, amount);
        ensureMinimumBalance(account, amount);
    }

    /**
     * Guard for amounts that skipped the controller's format check. Runs before {@link #attempt}
     * records anything, because the log only accepts positive amounts.
     */
    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidAmountException("Amount must be greater than zero.");
        }
    }

    /** Business rule: no single movement may exceed the per-transaction limit. */
    private void validateAmount(BigDecimal amount) {
        if (amount.compareTo(properties.maxTransactionAmount()) > 0) {
            throw new InvalidAmountException("Amount cannot exceed "
                    + Money.format(properties.maxTransactionAmount()) + " per transaction.");
        }
    }

    /**
     * Business rule: money leaving an account today, including this amount, stays within the daily
     * limit. The account row is locked, so no other debit of this account can be added to today's
     * total between this check and the commit.
     */
    private void ensureWithinDailyLimit(Account account, BigDecimal amount) {
        LocalDateTime startOfToday = LocalDate.now(clock).atStartOfDay();
        BigDecimal usedToday = transactionRepository.sumOutgoingSince(account.accountNumber(), startOfToday);
        BigDecimal limit = properties.dailyWithdrawalLimit();
        if (usedToday.add(amount).compareTo(limit) > 0) {
            BigDecimal remaining = limit.subtract(usedToday).max(BigDecimal.ZERO);
            throw new DailyLimitExceededException("The daily withdrawal limit is " + Money.format(limit)
                    + ". You can withdraw or transfer at most " + Money.format(remaining) + " more today.");
        }
    }

    /** Business rule: a debit must leave at least the account type's minimum balance. */
    private static void ensureMinimumBalance(Account account, BigDecimal amount) {
        BigDecimal minimum = account.minimumBalance();
        if (account.balance().subtract(amount).compareTo(minimum) >= 0) {
            return;
        }
        BigDecimal maxAllowed = account.balance().subtract(minimum).max(BigDecimal.ZERO);
        throw new MinimumBalanceException("A minimum balance of " + Money.format(minimum) + " must be kept in a "
                + account.accountType() + " account. You can debit at most " + Money.format(maxAllowed) + ".");
    }
}
