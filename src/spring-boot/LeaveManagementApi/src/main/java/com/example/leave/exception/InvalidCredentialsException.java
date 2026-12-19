package com.example.leave.exception;

import org.springframework.http.HttpStatus;

/**
 * Login failed. Answered with 401 Unauthorized. The message never says whether the email or the password
 * was wrong, so it cannot be used to find out which emails have an account.
 */
public class InvalidCredentialsException extends LeaveManagementException {

    /** Creates the exception with its fixed message. */
    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "Login failed", "Email or password is incorrect.");
    }
}
