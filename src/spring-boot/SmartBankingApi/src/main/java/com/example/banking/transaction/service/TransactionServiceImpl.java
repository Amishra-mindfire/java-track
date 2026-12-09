package com.example.banking.transaction.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.banking.account.model.Account;
import com.example.banking.account.model.AccountStatus;
import com.example.banking.account.service.AccountService;
import com.example.banking.common.config.BankingProperties;
import com.example.banking.common.exception.BankingException;
import com.example.banking.common.security.Caller;
import com.example.banking.common.util.Money;
import com.example.banking.transaction.exception.DailyLimitExceededException;
import com.example.banking.transaction.exception.InvalidAmountException;
import com.example.banking.transaction.exception.InvalidTransactionException;
import com.example.banking.transaction.exception.MinimumBalanceException;
import com.example.banking.transaction.model.Transaction;
import com.example.banking.transaction.model.TransactionStatus;
import com.example.banking.transaction.model.TransactionType;
import com.example.banking.transaction.repository.TransactionRepository;

/**
 * Default {@link TransactionService}.
 * <p>
 * Each public method follows the same shape: find the account(s) and check ownership, then run
 * the rule checks and the balance update inside {@link #attempt}, which records the outcome.
 */
@Service
public class TransactionServiceImpl implements TransactionService {

    private final AccountService accountService;
    private final TransactionRepository transactionRepository;
    private final BankingProperties properties;
    private final Clock clock;

    /**
     * @param accountService        account lookups, state checks and balance updates
     * @param transactionRepository the transaction log
     * @param properties            bank-wide limits
     * @param clock                 source of "now" and "today"
     */
    public TransactionServiceImpl(AccountService accountService, TransactionRepository transactionRepository,
                                  BankingProperties properties, Clock clock) {
        this.accountService = accountService;
        this.transactionRepository = transactionRepository;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public Transaction makeInitialDeposit(Caller caller, String accountNumber, BigDecimal amount) {
        Account account = accountService.getOwnedAccount(caller, accountNumber);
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
    public Transaction deposit(Caller caller, String accountNumber, BigDecimal amount) {
        Account account = accountService.getOwnedAccount(caller, accountNumber);
        return attempt(TransactionType.DEPOSIT, null, accountNumber, amount, () -> {
            accountService.requireStatus(account, AccountStatus.ACTIVE);
            validateAmount(amount);
            accountService.updateBalance(accountNumber, account.balance().add(amount));
        });
    }

    @Override
    public Transaction withdraw(Caller caller, String accountNumber, BigDecimal amount) {
        Account account = accountService.getOwnedAccount(caller, accountNumber);
        return attempt(TransactionType.WITHDRAWAL, accountNumber, null, amount, () -> {
            checkDebit(account, amount);
            accountService.updateBalance(accountNumber, account.balance().subtract(amount));
        });
    }

    @Override
    public Transaction transfer(Caller caller, String fromAccountNumber, String toAccountNumber, BigDecimal amount) {
        if (fromAccountNumber.equals(toAccountNumber)) {
            throw new InvalidTransactionException("Source and destination accounts must be different.");
        }
        Account source = accountService.getOwnedAccount(caller, fromAccountNumber);
        Account destination = accountService.getAccount(toAccountNumber);

        return attempt(TransactionType.TRANSFER, fromAccountNumber, toAccountNumber, amount, () -> {
            checkDebit(source, amount);
            accountService.requireStatus(destination, AccountStatus.ACTIVE);
            accountService.updateBalance(fromAccountNumber, source.balance().subtract(amount));
            accountService.updateBalance(toAccountNumber, destination.balance().add(amount));
        });
    }

    @Override
    public Account closeAccount(Caller caller, String accountNumber) {
        Account account = accountService.getOwnedAccount(caller, accountNumber);
        if (account.status() == AccountStatus.PENDING_INITIAL_DEPOSIT) {
            accountService.updateBalanceAndStatus(accountNumber, account.balance(), AccountStatus.CLOSED);
        } else {
            accountService.requireStatus(account, AccountStatus.ACTIVE);
            accountService.updateBalanceAndStatus(accountNumber, BigDecimal.ZERO.setScale(2), AccountStatus.CLOSED);
            record(TransactionType.CLOSURE_PAYOUT, accountNumber, null, account.balance(),
                    TransactionStatus.SUCCESS, null);
        }
        return accountService.getAccount(accountNumber);
    }

    @Override
    public List<Transaction> getHistory(Caller caller, String accountNumber) {
        accountService.viewAccount(caller, accountNumber);
        return transactionRepository.findByAccount(accountNumber);
    }

    // ---------------------------------------------------------------------------------------
    // Shared helpers: each rule is written once and reused by every operation that needs it.
    // ---------------------------------------------------------------------------------------

    /**
     * Runs the rule checks and balance update of one money movement and records the outcome.
     * On success a {@code SUCCESS} entry is saved and returned; if a business rule refuses the
     * movement, a {@code FAILED} entry with the reason is saved and the exception is re-thrown.
     */
    private Transaction attempt(TransactionType type, String from, String to, BigDecimal amount, Runnable movement) {
        requirePositive(amount);
        try {
            movement.run();
        } catch (BankingException ex) {
            record(type, from, to, amount, TransactionStatus.FAILED, ex.getMessage());
            throw ex;
        }
        return record(type, from, to, amount, TransactionStatus.SUCCESS, null);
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

    /** Business rule: money leaving an account today, including this amount, stays within the daily limit. */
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

    /** Appends one entry to the transaction log with the next ID and the current time. */
    private Transaction record(TransactionType type, String from, String to, BigDecimal amount,
                               TransactionStatus status, String remarks) {
        Transaction transaction = new Transaction(transactionRepository.nextTransactionId(), type, from, to,
                amount, status, remarks, LocalDateTime.now(clock));
        transactionRepository.insert(transaction);
        return transaction;
    }
}
