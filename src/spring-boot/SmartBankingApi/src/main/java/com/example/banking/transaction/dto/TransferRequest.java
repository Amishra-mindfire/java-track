package com.example.banking.transaction.dto;

import java.math.BigDecimal;

import com.example.banking.common.validation.AccountNumber;
import com.example.banking.common.validation.InputNormalizer;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/**
 * Body of a transfer request.
 *
 * @param fromAccount one of the caller's active accounts
 * @param toAccount   any active account
 * @param amount      amount in rupees, positive, at most two decimal places
 */
public record TransferRequest(
        @AccountNumber String fromAccount,
        @AccountNumber String toAccount,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        @Digits(integer = 12, fraction = 2, message = "Amount can have at most 12 digits and 2 decimal places")
        BigDecimal amount) {

    /**
     * Trims the account numbers so stray spaces do not fail the format check.
     *
     * @param fromAccount source account number as typed
     * @param toAccount   destination account number as typed
     * @param amount      amount to transfer
     */
    public TransferRequest {
        fromAccount = InputNormalizer.trim(fromAccount);
        toAccount = InputNormalizer.trim(toAccount);
    }
}
