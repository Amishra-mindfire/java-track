package com.example.banking.common.security;

import org.springframework.http.HttpStatus;

import com.example.banking.common.exception.BankingException;

/**
 * Thrown when a request needs a logged-in user but none could be identified. Answered with
 * 401 Unauthorized.
 */
public class NotAuthenticatedException extends BankingException {

    /**
     * @param message explanation of what is missing
     */
    public NotAuthenticatedException(String message) {
        super(HttpStatus.UNAUTHORIZED, "Not authenticated", message);
    }
}
