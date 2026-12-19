package com.example.leave.exception;

import org.springframework.http.HttpStatus;

/**
 * The request clashes with the current state of the data, e.g. leave that overlaps other leave, or a
 * request that has already been decided. Answered with 409 Conflict.
 */
public class ConflictException extends LeaveManagementException {

    /**
     * @param message what the request clashes with
     */
    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, "Conflict", message);
    }
}
