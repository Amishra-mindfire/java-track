package com.example.banking.transaction.model;

/**
 * Outcome of a transaction attempt.
 */
public enum TransactionStatus {

    /** The money moved and the balances were updated. */
    SUCCESS,

    /** A business rule refused the attempt; no balance changed. Kept for the audit trail. */
    FAILED
}
