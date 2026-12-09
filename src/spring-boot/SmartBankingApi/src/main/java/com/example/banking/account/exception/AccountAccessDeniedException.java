package com.example.banking.account.exception;

import org.springframework.http.HttpStatus;

import com.example.banking.common.exception.BankingException;

/**
 * Thrown when a customer tries to use or view an account that belongs to someone else.
 * Answered with 403 Forbidden: the caller is logged in, but not allowed to touch this account.
 */
public class AccountAccessDeniedException extends BankingException {

    /**
     * @param accountNumber the account the caller tried to use
     */
    public AccountAccessDeniedException(String accountNumber) {
        super(HttpStatus.FORBIDDEN, "Access denied", "You do not have access to account " + accountNumber + ".");
    }
}
