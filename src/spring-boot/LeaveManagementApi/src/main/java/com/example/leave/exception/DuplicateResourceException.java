package com.example.leave.exception;

import org.springframework.http.HttpStatus;

/**
 * Something that must be unique is already taken. Answered with 409 Conflict.
 */
public class DuplicateResourceException extends LeaveManagementException {

    /**
     * @param message which field is taken, without repeating its value
     */
    public DuplicateResourceException(String message) {
        super(HttpStatus.CONFLICT, "Already exists", message);
    }
}
