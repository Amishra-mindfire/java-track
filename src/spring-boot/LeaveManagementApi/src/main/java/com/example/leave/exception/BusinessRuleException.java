package com.example.leave.exception;

import org.springframework.http.HttpStatus;

/**
 * The request is well-formed, but a rule of the company does not allow it. Answered with
 * 422 Unprocessable Content, which tells it apart from the 400 for malformed input.
 */
public class BusinessRuleException extends LeaveManagementException {

    /**
     * @param message the rule that was broken, worded for the user
     */
    public BusinessRuleException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Not allowed", message);
    }
}
