package com.example.banking.common.config;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Bank-wide limits, read from the {@code banking.*} properties in {@code application.properties}.
 * <p>
 * Keeping these in configuration rather than in code means a policy change (for example a higher
 * daily limit) needs no recompilation, and tests can use different values. {@code @Validated}
 * makes the application refuse to start if a value is missing or invalid.
 * <p>
 * Minimum balances are not here: they belong to each account type, see
 * {@code com.example.banking.account.model.AccountType}.
 *
 * @param maxTransactionAmount   largest amount allowed in one deposit, withdrawal or transfer
 * @param dailyWithdrawalLimit   most money that can leave one account (withdrawals plus outgoing transfers) per day
 * @param maxAccountsPerCustomer how many open accounts one customer may hold
 */
@Validated
@ConfigurationProperties(prefix = "banking")
public record BankingProperties(
        @NotNull @Positive BigDecimal maxTransactionAmount,
        @NotNull @Positive BigDecimal dailyWithdrawalLimit,
        @Min(1) int maxAccountsPerCustomer) {
}
