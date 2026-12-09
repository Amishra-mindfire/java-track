package com.example.banking.account.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A bank account, as stored in the {@code accounts} table.
 * <p>
 * The record is immutable: a balance or status change is written to the database by the
 * repository and the account is read again, so an object never holds a stale balance that
 * someone could save back by mistake.
 *
 * @param accountNumber system-generated number, e.g. {@code SB00000001}
 * @param customerId    ID of the owning customer
 * @param accountType   savings or current; decides the minimum balance
 * @param balance       current balance in rupees, two decimal places
 * @param status        where the account is in its lifecycle
 * @param createdAt     when the account was opened
 * @param updatedAt     when the balance or status last changed
 */
public record Account(
        String accountNumber,
        String customerId,
        AccountType accountType,
        BigDecimal balance,
        AccountStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    /**
     * @return true if the account can make deposits, withdrawals and transfers
     */
    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    /**
     * @return the balance this account must keep, taken from its type
     */
    public BigDecimal minimumBalance() {
        return accountType.getMinimumBalance();
    }
}
