package com.example.leave.exception;

import org.springframework.http.HttpStatus;

/**
 * Base class of every error the application raises on purpose.
 * <p>
 * Each subclass fixes the HTTP status and title, so {@link GlobalExceptionHandler} needs only one
 * method for all of them. It is unchecked because {@code @Transactional} rolls back on unchecked
 * exceptions by default.
 * <p>
 * The message is shown to the client and written to the log, so it must not contain personal data
 * such as an email address.
 */
public abstract class LeaveManagementException extends RuntimeException {

    private final HttpStatus status;
    private final String title;

    /**
     * @param status  HTTP status to answer with
     * @param title   short name for this kind of error, the same every time
     * @param message what went wrong in this case, without personal data
     */
    protected LeaveManagementException(HttpStatus status, String title, String message) {
        super(message);
        this.status = status;
        this.title = title;
    }

    /**
     * @return HTTP status to answer with
     */
    public HttpStatus getStatus() {
        return status;
    }

    /**
     * @return short name for this kind of error
     */
    public String getTitle() {
        return title;
    }
}
