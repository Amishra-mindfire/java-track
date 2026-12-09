package com.example.banking.auth.exception;

import org.springframework.http.HttpStatus;

import com.example.banking.common.exception.BankingException;

/**
 * Thrown when a login's email or password is wrong. Answered with 401 Unauthorized.
 * <p>
 * The message deliberately does not say which of the two was wrong, so the login endpoint cannot
 * be used to find out which emails are registered.
 */
public class InvalidCredentialsException extends BankingException {

    /** Creates the exception with the fixed, non-revealing message. */
    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "Invalid credentials", "Email or password is incorrect.");
    }
}
