package com.example.banking.account.exception;

import org.springframework.http.HttpStatus;

import com.example.banking.common.exception.BankingException;

/**
 * Thrown when a customer who already has the maximum number of open accounts tries to open
 * another. Answered with 409 Conflict.
 */
public class AccountLimitExceededException extends BankingException {

    /**
     * @param limit the maximum number of open accounts per customer
     */
    public AccountLimitExceededException(int limit) {
        super(HttpStatus.CONFLICT, "Account limit reached",
                "A customer can hold at most " + limit + " open accounts.");
    }
}
