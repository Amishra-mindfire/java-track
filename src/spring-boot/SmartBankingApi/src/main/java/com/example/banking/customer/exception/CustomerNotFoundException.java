package com.example.banking.customer.exception;

import org.springframework.http.HttpStatus;

import com.example.banking.common.exception.BankingException;

/**
 * Thrown when no customer has the requested ID. Answered with 404 Not Found.
 */
public class CustomerNotFoundException extends BankingException {

    /**
     * @param customerId the ID that was looked up
     */
    public CustomerNotFoundException(String customerId) {
        super(HttpStatus.NOT_FOUND, "Customer not found", "Customer not found: " + customerId);
    }
}
