package com.example.banking.transaction.exception;

import org.springframework.http.HttpStatus;

import com.example.banking.common.exception.BankingException;

/**
 * Thrown when a withdrawal or transfer would leave less than the account type's minimum
 * balance. Answered with 422 Unprocessable Content.
 */
public class MinimumBalanceException extends BankingException {

    /**
     * @param message explanation including the minimum balance and the most that can be debited
     */
    public MinimumBalanceException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Minimum balance required", message);
    }
}
