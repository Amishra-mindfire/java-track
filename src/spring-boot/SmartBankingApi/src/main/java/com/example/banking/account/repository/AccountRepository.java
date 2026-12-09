package com.example.banking.account.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.example.banking.account.model.Account;
import com.example.banking.account.model.AccountStatus;

/**
 * Data access for accounts.
 */
public interface AccountRepository {

    /**
     * @return a new, unused account number such as {@code SB00000001}
     */
    String nextAccountNumber();

    /**
     * Inserts a new account.
     *
     * @param account the account to store; its number must come from {@link #nextAccountNumber()}
     */
    void insert(Account account);

    /**
     * Plain read, for showing an account. Do not use the result to decide a balance change:
     * another request could change the balance right after this read.
     *
     * @param accountNumber number to look up
     * @return the account, or empty if it does not exist
     */
    Optional<Account> findByNumber(String accountNumber);

    /**
     * Reads an account and locks its row until the current database transaction ends
     * ({@code SELECT ... FOR UPDATE}). Another request that wants the same row waits, so two
     * withdrawals can never both read the old balance. Must be called inside a transaction.
     *
     * @param accountNumber number to look up and lock
     * @return the locked account, or empty if it does not exist
     */
    Optional<Account> findByNumberForUpdate(String accountNumber);

    /**
     * @param customerId owner to look up
     * @return the customer's accounts, oldest first
     */
    List<Account> findByCustomerId(String customerId);

    /**
     * @param customerId owner to count for
     * @return how many of the customer's accounts are not closed
     */
    int countOpenAccounts(String customerId);

    /**
     * Writes a new balance and refreshes {@code updated_at}.
     *
     * @param accountNumber account to change
     * @param newBalance    the balance after the money movement
     */
    void updateBalance(String accountNumber, BigDecimal newBalance);

    /**
     * Writes a new balance and status together, e.g. for activation or closure.
     *
     * @param accountNumber account to change
     * @param newBalance    the new balance
     * @param newStatus     the new status
     */
    void updateBalanceAndStatus(String accountNumber, BigDecimal newBalance, AccountStatus newStatus);

    /**
     * Writes a new status and refreshes {@code updated_at}, e.g. to freeze an account.
     *
     * @param accountNumber account to change
     * @param newStatus     the new status
     */
    void updateStatus(String accountNumber, AccountStatus newStatus);
}
