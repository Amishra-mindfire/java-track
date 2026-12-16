package com.example.leave.exception;

import org.springframework.http.HttpStatus;

/**
 * The requested object does not exist. Answered with 404 Not Found.
 */
public class ResourceNotFoundException extends LeaveManagementException {

    /**
     * @param resource what was looked for, e.g. {@code "Employee"}
     * @param id       the ID that was not found
     */
    public ResourceNotFoundException(String resource, Long id) {
        super(HttpStatus.NOT_FOUND, "Not found", resource + " " + id + " does not exist.");
    }
}
