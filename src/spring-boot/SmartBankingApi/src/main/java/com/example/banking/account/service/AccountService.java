package com.example.banking.account.service;

import java.math.BigDecimal;
import java.util.List;

import com.example.banking.account.model.Account;
import com.example.banking.account.model.AccountStatus;
import com.example.banking.account.model.AccountType;
import com.example.banking.common.security.Caller;

/**
 * Business operations on accounts: opening, viewing, the account lifecycle and ownership.
 * <p>
 * The transaction module moves money through the {@code lock...}, {@code requireStatus} and
 * {@code update...} methods instead of using the repository itself, so every rule about accounts
 * stays in this module.
 */
public interface AccountService {

    /**
     * Opens a new account for the caller. The account number is generated straight away, but the
     * account stays {@link AccountStatus#PENDING_INITIAL_DEPOSIT} with a zero balance until an
     * initial deposit of at least the type's minimum balance is made.
     *
     * @param caller      the customer opening the account
     * @param accountType savings or current
     * @return the new, pending account
     * @throws com.example.banking.account.exception.AccountLimitExceededException if the customer
     *         already has the maximum number of open accounts
     */
    Account openAccount(Caller caller, AccountType accountType);

    /**
     * @param caller the customer whose accounts to list
     * @return the caller's accounts, oldest first
     */
    List<Account> getMyAccounts(Caller caller);

    /**
     * Returns an account for viewing: its owner or a staff user may see it.
     *
     * @param caller        the user making the request
     * @param accountNumber number to look up
     * @return the account
     * @throws com.example.banking.account.exception.AccountNotFoundException     if it does not exist
     * @throws com.example.banking.account.exception.AccountAccessDeniedException if the caller may not see it
     */
    Account viewAccount(Caller caller, String accountNumber);

    /**
     * Returns any account without an ownership check or lock, for display only.
     *
     * @param accountNumber number to look up
     * @return the account
     * @throws com.example.banking.account.exception.AccountNotFoundException if it does not exist
     */
    Account getAccount(String accountNumber);

    /**
     * Reads an account and locks its row until the surrounding database transaction ends, so no
     * other request can change its balance in the meantime. Must be called inside a transaction.
     *
     * @param accountNumber number to look up and lock
     * @return the locked account, with its latest balance
     * @throws com.example.banking.account.exception.AccountNotFoundException if it does not exist
     */
    Account lockAccount(String accountNumber);

    /**
     * Locks an account (see {@link #lockAccount}) and checks that the caller owns it. Used before
     * moving money out of or changing an account; staff cannot do that to a customer's account.
     *
     * @param caller        the user making the request
     * @param accountNumber number to look up and lock
     * @return the locked account
     * @throws com.example.banking.account.exception.AccountNotFoundException     if it does not exist
     * @throws com.example.banking.account.exception.AccountAccessDeniedException if the caller is not the owner
     */
    Account lockOwnedAccount(Caller caller, String accountNumber);

    /**
     * @param caller  the user making the request
     * @param account the account to check
     * @throws com.example.banking.account.exception.AccountAccessDeniedException if the caller is not the owner
     */
    void requireOwner(Caller caller, Account account);

    /**
     * Checks that an account is in the status an operation needs.
     *
     * @param account  the account to check
     * @param required the status the operation needs
     * @throws com.example.banking.account.exception.AccountNotActiveException if the status differs
     */
    void requireStatus(Account account, AccountStatus required);

    /**
     * Saves a new balance after a money movement. Must be called inside a transaction that
     * locked the account.
     *
     * @param accountNumber account to change
     * @param newBalance    the balance after the movement; never below zero
     */
    void updateBalance(String accountNumber, BigDecimal newBalance);

    /**
     * Saves a new balance and status together, e.g. for activation or closure. Must be called
     * inside a transaction that locked the account.
     *
     * @param accountNumber account to change
     * @param newBalance    the new balance
     * @param newStatus     the new status
     */
    void updateBalanceAndStatus(String accountNumber, BigDecimal newBalance, AccountStatus newStatus);

    /**
     * Staff action: blocks an active account, e.g. on suspected fraud.
     *
     * @param accountNumber account to freeze
     * @return the frozen account
     * @throws com.example.banking.account.exception.AccountNotActiveException if the account is not active
     */
    Account freezeAccount(String accountNumber);

    /**
     * Staff action: re-activates a frozen account.
     *
     * @param accountNumber account to unfreeze
     * @return the active account
     * @throws com.example.banking.account.exception.AccountNotActiveException if the account is not frozen
     */
    Account unfreezeAccount(String accountNumber);
}
