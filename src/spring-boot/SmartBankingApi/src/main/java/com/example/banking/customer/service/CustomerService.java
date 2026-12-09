package com.example.banking.customer.service;

import java.time.LocalDate;
import java.util.List;

import com.example.banking.common.security.Caller;
import com.example.banking.customer.model.Customer;

/**
 * Business operations on customers. This is the only entry point other modules use to reach
 * customer data.
 */
public interface CustomerService {

    /** Youngest age at which a person can become a customer. */
    int MINIMUM_AGE = 18;

    /**
     * Registers a new customer after checking the bank's rules: the person must be an adult,
     * and the email and phone number must not already be in use.
     * <p>
     * The arguments must already be in the correct format (checked by the controller layer).
     *
     * @param fullName    trimmed full name
     * @param email       lower-cased email address
     * @param phone       10-digit mobile number
     * @param dateOfBirth date of birth, in the past
     * @return the stored customer with its generated ID
     * @throws com.example.banking.customer.exception.CustomerNotEligibleException if younger than {@link #MINIMUM_AGE}
     * @throws com.example.banking.customer.exception.DuplicateCustomerException   if the email or phone is taken
     */
    Customer register(String fullName, String email, String phone, LocalDate dateOfBirth);

    /**
     * Returns a customer profile, if the caller may see it: customers see only their own, staff see any.
     *
     * @param caller     the user making the request
     * @param customerId ID to look up
     * @return the customer
     * @throws com.example.banking.customer.exception.CustomerNotFoundException if no customer has that ID,
     *         or the caller may not see it (so callers cannot probe which IDs exist)
     */
    Customer getCustomer(Caller caller, String customerId);

    /**
     * @param customerId ID to check
     * @throws com.example.banking.customer.exception.CustomerNotFoundException if no customer has that ID
     */
    void requireExists(String customerId);

    /**
     * @return every customer, oldest first (staff only; enforced by the security layer)
     */
    List<Customer> getAllCustomers();
}
