package com.example.banking.customer.exception;

import org.springframework.http.HttpStatus;

import com.example.banking.common.exception.BankingException;

/**
 * Thrown when a registration uses an email or phone number that another customer already has.
 * Answered with 409 Conflict.
 */
public class DuplicateCustomerException extends BankingException {

    /**
     * @param field the field that clashed, e.g. "email"
     * @param value the value that is already taken
     */
    public DuplicateCustomerException(String field, String value) {
        super(HttpStatus.CONFLICT, "Customer already exists",
                "A customer with " + field + " " + value + " already exists.");
    }
}
