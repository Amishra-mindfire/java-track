package com.example.banking.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Base type of every business-rule failure in the bank.
 * <p>
 * Each subclass fixes the HTTP status and a short title, so one handler in
 * {@code GlobalExceptionHandler} can turn any of them into an error response without a
 * separate method per exception. It extends {@link RuntimeException} for two reasons:
 * service methods do not need {@code throws} clauses, and Spring's {@code @Transactional}
 * rolls back on unchecked exceptions by default.
 */
public abstract class BankingException extends RuntimeException {

    /** HTTP status the API answers with for this failure. */
    private final HttpStatus status;

    /** Short, fixed summary of this kind of failure, used as the problem title. */
    private final String title;

    /**
     * @param status  HTTP status the API should answer with
     * @param title   short, fixed summary of the problem type, e.g. "Account not found"
     * @param message detailed explanation for this occurrence, shown to the client
     */
    protected BankingException(HttpStatus status, String title, String message) {
        super(message);
        this.status = status;
        this.title = title;
    }

    /**
     * @return the HTTP status for this failure
     */
    public HttpStatus getStatus() {
        return status;
    }

    /**
     * @return the short, fixed summary of this kind of failure
     */
    public String getTitle() {
        return title;
    }
}
