package com.example.banking.account.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.example.banking.account.model.Account;
import com.example.banking.account.model.AccountStatus;
import com.example.banking.account.model.AccountType;

/**
 * Account data returned by the API, including the minimum balance so a client can show how much
 * can be withdrawn.
 *
 * @param accountNumber  system-generated number
 * @param customerId     owner
 * @param accountType    savings or current
 * @param balance        current balance
 * @param minimumBalance balance the account must keep; also the minimum initial deposit
 * @param status         lifecycle status
 * @param createdAt      when the account was opened
 * @param updatedAt      when it last changed
 */
public record AccountResponse(
        String accountNumber,
        String customerId,
        AccountType accountType,
        BigDecimal balance,
        BigDecimal minimumBalance,
        AccountStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    /**
     * @param account the stored account
     * @return its API representation
     */
    public static AccountResponse from(Account account) {
        return new AccountResponse(account.accountNumber(), account.customerId(), account.accountType(),
                account.balance(), account.minimumBalance(), account.status(),
                account.createdAt(), account.updatedAt());
    }
}
