package com.example.banking.account.model;

import java.math.BigDecimal;

/**
 * Kinds of account the bank offers, each with its own minimum balance.
 * <p>
 * The minimum balance is both the smallest allowed initial deposit and the balance a
 * withdrawal or transfer must leave behind. Keeping it on the enum means the rule travels
 * with the account type, so code never has to look it up elsewhere.
 */
public enum AccountType {

    /** Personal savings account; minimum balance ₹2,000. */
    SAVINGS(new BigDecimal("2000.00")),

    /** Business current account; minimum balance ₹10,000. */
    CURRENT(new BigDecimal("10000.00"));

    private final BigDecimal minimumBalance;

    AccountType(BigDecimal minimumBalance) {
        this.minimumBalance = minimumBalance;
    }

    /**
     * @return the balance this account type must always keep, and the minimum initial deposit
     */
    public BigDecimal getMinimumBalance() {
        return minimumBalance;
    }
}
