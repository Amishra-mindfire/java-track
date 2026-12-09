package com.example.banking.transaction.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.example.banking.transaction.model.Transaction;

/**
 * Data access for the transaction log. Entries are only ever inserted, never changed or deleted.
 */
public interface TransactionRepository {

    /**
     * @return a new, unused transaction ID such as {@code TXN000001}
     */
    String nextTransactionId();

    /**
     * Appends an entry to the log.
     *
     * @param transaction the entry; its ID must come from {@link #nextTransactionId()}
     */
    void insert(Transaction transaction);

    /**
     * @param accountNumber account to look up
     * @return every entry the account sent or received, newest first
     */
    List<Transaction> findByAccount(String accountNumber);

    /**
     * Adds up the money that successfully left an account (withdrawals and outgoing transfers)
     * since a point in time. Used for the daily withdrawal limit.
     *
     * @param accountNumber account to sum for
     * @param since         start of the period, usually midnight today
     * @return the total, or zero if nothing left the account
     */
    BigDecimal sumOutgoingSince(String accountNumber, LocalDateTime since);
}
