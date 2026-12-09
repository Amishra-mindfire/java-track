package com.example.banking.customer.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.example.banking.customer.model.Customer;

/**
 * Customer data returned by the API. Separate from the {@link Customer} model so the JSON shape
 * can stay stable even if the stored model changes.
 *
 * @param customerId  system-generated ID
 * @param fullName    full name
 * @param email       email address
 * @param phone       mobile number
 * @param dateOfBirth date of birth
 * @param createdAt   registration time
 */
public record CustomerResponse(
        String customerId,
        String fullName,
        String email,
        String phone,
        LocalDate dateOfBirth,
        LocalDateTime createdAt) {

    /**
     * @param customer the stored customer
     * @return its API representation
     */
    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(customer.customerId(), customer.fullName(), customer.email(),
                customer.phone(), customer.dateOfBirth(), customer.createdAt());
    }
}
