package com.example.banking.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an amount breaks a money rule: not positive, above the per-transaction limit,
 * or an initial deposit below the account type's minimum. Answered with 422 Unprocessable
 * Content: the request is well-formed, but the bank's rules refuse it.
 */
public class InvalidAmountException extends BankingException {

    /**
     * @param message explanation including the limit that was broken
     */
    public InvalidAmountException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Invalid amount", message);
    }
}
