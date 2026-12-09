package com.example.banking.transaction.service;

import java.math.BigDecimal;
import java.util.List;

import com.example.banking.account.model.Account;
import com.example.banking.common.security.Caller;
import com.example.banking.transaction.model.Transaction;

/**
 * Money movements and transaction history.
 * <p>
 * Every amount passed in must already be well-formed (positive, at most two decimals), which the
 * controller layer checks. This service applies the bank's rules: account state, ownership,
 * per-transaction limit, daily limit and minimum balance. A refused movement on an account the
 * caller owns is recorded as a {@code FAILED} transaction and then reported as an exception.
 */
public interface TransactionService {

    /**
     * Funds a pending account and activates it. The amount must be at least the account type's
     * minimum balance (₹2,000 for savings, ₹10,000 for current).
     *
     * @param caller        owner of the account
     * @param accountNumber pending account to fund
     * @param amount        deposit amount
     * @return the recorded transaction
     */
    Transaction makeInitialDeposit(Caller caller, String accountNumber, BigDecimal amount);

    /**
     * Pays money into an active account.
     *
     * @param caller        owner of the account
     * @param accountNumber account to credit
     * @param amount        deposit amount
     * @return the recorded transaction
     */
    Transaction deposit(Caller caller, String accountNumber, BigDecimal amount);

    /**
     * Takes money out of an active account, keeping the minimum balance and the daily limit.
     *
     * @param caller        owner of the account
     * @param accountNumber account to debit
     * @param amount        withdrawal amount
     * @return the recorded transaction
     */
    Transaction withdraw(Caller caller, String accountNumber, BigDecimal amount);

    /**
     * Moves money from one of the caller's active accounts to any other active account.
     *
     * @param caller             owner of the source account
     * @param fromAccountNumber  account to debit
     * @param toAccountNumber    account to credit
     * @param amount             transfer amount
     * @return the recorded transaction
     */
    Transaction transfer(Caller caller, String fromAccountNumber, String toAccountNumber, BigDecimal amount);

    /**
     * Closes an account: pays out the remaining balance (recorded as a closure payout) and marks
     * the account closed. A pending account with no money is simply closed.
     *
     * @param caller        owner of the account
     * @param accountNumber account to close
     * @return the closed account
     */
    Account closeAccount(Caller caller, String accountNumber);

    /**
     * @param caller        owner of the account, or staff
     * @param accountNumber account to look up
     * @return every transaction the account sent or received, newest first
     */
    List<Transaction> getHistory(Caller caller, String accountNumber);
}
