package com.example.banking.account.dto;

import com.example.banking.account.model.AccountType;

import jakarta.validation.constraints.NotNull;

/**
 * Body of an open-account request.
 *
 * @param accountType {@code SAVINGS} (minimum balance ₹2,000) or {@code CURRENT} (minimum ₹10,000)
 */
public record OpenAccountRequest(
        @NotNull(message = "Account type is required: SAVINGS or CURRENT")
        AccountType accountType) {
}
