package com.example.banking.account.exception;

import org.springframework.http.HttpStatus;

import com.example.banking.common.exception.BankingException;

/**
 * Thrown when no account has the requested number. Answered with 404 Not Found.
 */
public class AccountNotFoundException extends BankingException {

    /**
     * @param accountNumber the number that was looked up
     */
    public AccountNotFoundException(String accountNumber) {
        super(HttpStatus.NOT_FOUND, "Account not found", "Account not found: " + accountNumber);
    }
}
