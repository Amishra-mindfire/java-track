package com.example.banking.account.model;

/**
 * Lifecycle of an account.
 * <pre>
 *   PENDING_INITIAL_DEPOSIT --initial deposit--> ACTIVE --admin--> FROZEN --admin--> ACTIVE
 *                                                ACTIVE --owner--> CLOSED (final)
 * </pre>
 */
public enum AccountStatus {

    /** Account number generated, but no money yet. Only an initial deposit is allowed. */
    PENDING_INITIAL_DEPOSIT,

    /** Funded with at least the minimum balance; all transactions are allowed. */
    ACTIVE,

    /** Blocked by an administrator, for example on suspected fraud; no transactions allowed. */
    FROZEN,

    /** Closed by its owner after the balance was paid out; final state. */
    CLOSED
}
