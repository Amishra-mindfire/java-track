package com.example.banking.account.exception;

import org.springframework.http.HttpStatus;

import com.example.banking.common.exception.BankingException;

/**
 * Thrown when an operation needs an account in a particular state and the account is in
 * another one, e.g. a withdrawal from a pending, frozen or closed account, or a second initial
 * deposit. Answered with 409 Conflict, because the request is valid but clashes with the
 * account's current state.
 */
public class AccountNotActiveException extends BankingException {

    /**
     * @param message explanation naming the account, its status and what is needed
     */
    public AccountNotActiveException(String message) {
        super(HttpStatus.CONFLICT, "Account not in required state", message);
    }
}
