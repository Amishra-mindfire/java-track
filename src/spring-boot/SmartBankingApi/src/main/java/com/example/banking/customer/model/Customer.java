package com.example.banking.customer.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A bank customer, as stored in the {@code customers} table.
 * <p>
 * A record is immutable: a customer's details never change after registration in this
 * version of the API, so there are no setters to misuse.
 *
 * @param customerId  system-generated ID, e.g. {@code CUST0001}
 * @param fullName    the customer's full name, already trimmed
 * @param email       lower-cased email address, unique across customers
 * @param phone       10-digit Indian mobile number, unique across customers
 * @param dateOfBirth date of birth; the customer must be an adult
 * @param createdAt   when the customer registered
 */
public record Customer(
        String customerId,
        String fullName,
        String email,
        String phone,
        LocalDate dateOfBirth,
        LocalDateTime createdAt) {
}
