package com.example.banking.transaction.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/**
 * Body of a deposit, initial deposit or withdrawal request.
 * <p>
 * Only the format is checked here: present, positive, at most two decimal places. Limits that
 * depend on the account (minimum balance, daily limit) are checked by {@code TransactionService}.
 *
 * @param amount amount in rupees, e.g. {@code 2500} or {@code 2500.50}
 */
public record AmountRequest(
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        @Digits(integer = 12, fraction = 2, message = "Amount can have at most 12 digits and 2 decimal places")
        BigDecimal amount) {
}
