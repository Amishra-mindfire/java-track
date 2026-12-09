package com.example.banking.transaction.model;

/**
 * Kinds of money movement recorded in the transaction log.
 */
public enum TransactionType {

    /** First deposit that activates a pending account. */
    INITIAL_DEPOSIT,

    /** Money paid into an active account. */
    DEPOSIT,

    /** Money taken out of an active account. */
    WITHDRAWAL,

    /** Money moved from one active account to another. */
    TRANSFER,

    /** Remaining balance paid out when an account is closed. */
    CLOSURE_PAYOUT
}
