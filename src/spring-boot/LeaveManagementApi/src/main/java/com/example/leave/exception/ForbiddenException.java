package com.example.leave.exception;

import org.springframework.http.HttpStatus;

/**
 * The user is logged in and has the right role, but the data belongs to someone they may not see or
 * change. Answered with 403 Forbidden.
 */
public class ForbiddenException extends LeaveManagementException {

    /**
     * @param message what the user may do instead
     */
    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, "Access denied", message);
    }
}
