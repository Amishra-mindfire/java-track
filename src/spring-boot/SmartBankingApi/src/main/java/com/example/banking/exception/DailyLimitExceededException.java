package com.example.banking.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a withdrawal or transfer would take today's outgoing total above the daily
 * withdrawal limit. Answered with 422 Unprocessable Content.
 */
public class DailyLimitExceededException extends BankingException {

    /**
     * @param message explanation including the limit and how much is still allowed today
     */
    public DailyLimitExceededException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Daily limit exceeded", message);
    }
}
