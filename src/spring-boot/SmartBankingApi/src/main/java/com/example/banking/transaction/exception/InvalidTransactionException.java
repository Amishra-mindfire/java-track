package com.example.banking.transaction.exception;

import org.springframework.http.HttpStatus;

import com.example.banking.common.exception.BankingException;

/**
 * Thrown for a transaction that makes no sense regardless of amounts, such as a transfer
 * from an account to itself. Answered with 422 Unprocessable Content.
 */
public class InvalidTransactionException extends BankingException {

    /**
     * @param message explanation of why the transaction is refused
     */
    public InvalidTransactionException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Invalid transaction", message);
    }
}
