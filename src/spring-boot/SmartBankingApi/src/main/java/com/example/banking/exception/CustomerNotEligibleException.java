package com.example.banking.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a person does not meet the bank's conditions to become a customer, such as the
 * minimum age. Answered with 422 Unprocessable Content.
 */
public class CustomerNotEligibleException extends BankingException {

    /**
     * @param message explanation of the condition that is not met
     */
    public CustomerNotEligibleException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Not eligible", message);
    }
}
