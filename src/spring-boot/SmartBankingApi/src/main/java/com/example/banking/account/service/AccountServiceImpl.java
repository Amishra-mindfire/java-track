package com.example.banking.account.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.example.banking.account.exception.AccountAccessDeniedException;
import com.example.banking.account.exception.AccountLimitExceededException;
import com.example.banking.account.exception.AccountNotActiveException;
import com.example.banking.account.exception.AccountNotFoundException;
import com.example.banking.account.model.Account;
import com.example.banking.account.model.AccountStatus;
import com.example.banking.account.model.AccountType;
import com.example.banking.account.repository.AccountRepository;
import com.example.banking.common.config.BankingProperties;
import com.example.banking.common.logging.AuditLog;
import com.example.banking.common.security.Caller;
import com.example.banking.common.util.Money;
import com.example.banking.customer.service.CustomerService;

/**
 * Default {@link AccountService}, backed by {@link AccountRepository}.
 * <p>
 * Transaction settings:
 * <ul>
 *   <li>Reads use {@code readOnly = true}: the driver and database may skip write bookkeeping,
 *       and it documents that the method changes nothing.</li>
 *   <li>Changes use {@code @Transactional}: all their SQL commits together or not at all.</li>
 *   <li>Lock and update helpers use {@code Propagation.MANDATORY}: they throw if called without
 *       a surrounding transaction, because a lock released straight away protects nothing.</li>
 * </ul>
 */
@Service
public class AccountServiceImpl implements AccountService {

    private final AccountRepository accountRepository;
    private final CustomerService customerService;
    private final BankingProperties properties;
    private final Clock clock;

    /**
     * @param accountRepository account storage
     * @param customerService   used to check that the owning customer exists
     * @param properties        bank-wide limits, e.g. accounts per customer
     * @param clock             source of the current time for new accounts
     */
    public AccountServiceImpl(AccountRepository accountRepository, CustomerService customerService,
                              BankingProperties properties, Clock clock) {
        this.accountRepository = accountRepository;
        this.customerService = customerService;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Account openAccount(Caller caller, AccountType accountType) {
        String customerId = caller.customerId();
        customerService.requireExists(customerId);
        if (accountRepository.countOpenAccounts(customerId) >= properties.maxAccountsPerCustomer()) {
            throw new AccountLimitExceededException(properties.maxAccountsPerCustomer());
        }

        LocalDateTime now = LocalDateTime.now(clock);
        Account account = new Account(accountRepository.nextAccountNumber(), customerId, accountType,
                BigDecimal.ZERO.setScale(2), AccountStatus.PENDING_INITIAL_DEPOSIT, now, now);
        accountRepository.insert(account);
        AuditLog.info("ACCOUNT_OPENED account={} customer={} type={}", account.accountNumber(), customerId,
                accountType);
        return account;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Account> getMyAccounts(Caller caller) {
        return accountRepository.findByCustomerId(caller.customerId());
    }

    @Override
    @Transactional(readOnly = true)
    public Account viewAccount(Caller caller, String accountNumber) {
        Account account = getAccount(accountNumber);
        if (!caller.isAdmin() && !caller.owns(account.customerId())) {
            throw new AccountAccessDeniedException(accountNumber);
        }
        return account;
    }

    @Override
    @Transactional(readOnly = true)
    public Account getAccount(String accountNumber) {
        return accountRepository.findByNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Account lockAccount(String accountNumber) {
        return accountRepository.findByNumberForUpdate(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Account lockOwnedAccount(Caller caller, String accountNumber) {
        Account account = lockAccount(accountNumber);
        requireOwner(caller, account);
        return account;
    }

    @Override
    public void requireOwner(Caller caller, Account account) {
        if (!caller.owns(account.customerId())) {
            throw new AccountAccessDeniedException(account.accountNumber());
        }
    }

    @Override
    public void requireStatus(Account account, AccountStatus required) {
        if (account.status() == required) {
            return;
        }
        throw new AccountNotActiveException(describeWrongStatus(account, required));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void updateBalance(String accountNumber, BigDecimal newBalance) {
        accountRepository.updateBalance(accountNumber, newBalance);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void updateBalanceAndStatus(String accountNumber, BigDecimal newBalance, AccountStatus newStatus) {
        accountRepository.updateBalanceAndStatus(accountNumber, newBalance, newStatus);
    }

    @Override
    @Transactional
    public Account freezeAccount(String accountNumber) {
        return changeStatus(accountNumber, AccountStatus.ACTIVE, AccountStatus.FROZEN);
    }

    @Override
    @Transactional
    public Account unfreezeAccount(String accountNumber) {
        return changeStatus(accountNumber, AccountStatus.FROZEN, AccountStatus.ACTIVE);
    }

    /**
     * Shared lifecycle step for freeze and unfreeze: locks the account so a withdrawal cannot run
     * at the same moment, checks the current status, writes the new one and returns the result.
     * Runs inside the caller's transaction (both public callers are {@code @Transactional}).
     */
    private Account changeStatus(String accountNumber, AccountStatus from, AccountStatus to) {
        Account account = accountRepository.findByNumberForUpdate(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
        requireStatus(account, from);
        accountRepository.updateStatus(accountNumber, to);
        // The staff user who did it is in the MDC, so it appears on this line without being passed in.
        AuditLog.warn("ACCOUNT_STATUS account={} from={} to={}", accountNumber, from, to);
        return accountRepository.findByNumber(accountNumber).orElseThrow();
    }

    /** Builds a message that tells the client what state the account is in and what to do. */
    private static String describeWrongStatus(Account account, AccountStatus required) {
        String number = account.accountNumber();
        return switch (account.status()) {
            case PENDING_INITIAL_DEPOSIT -> "Account " + number + " is pending its initial deposit of at least "
                    + Money.format(account.minimumBalance()) + ".";
            case ACTIVE -> required == AccountStatus.PENDING_INITIAL_DEPOSIT
                    ? "Account " + number + " is already active. Use a regular deposit to add money."
                    : "Account " + number + " is active, but this action needs it to be " + required + ".";
            case FROZEN -> "Account " + number + " is frozen. Please contact the bank.";
            case CLOSED -> "Account " + number + " is closed.";
        };
    }
}
