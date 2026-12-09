package com.example.banking.customer.repository;

import java.util.List;
import java.util.Optional;

import com.example.banking.customer.model.Customer;

/**
 * Data access for customers. Services depend on this interface, not on the JDBC class, so the
 * storage can change (or be mocked in a unit test) without touching business code.
 */
public interface CustomerRepository {

    /**
     * @return a new, unused customer ID such as {@code CUST0001}
     */
    String nextCustomerId();

    /**
     * Inserts a new customer.
     *
     * @param customer the customer to store; its ID must come from {@link #nextCustomerId()}
     */
    void insert(Customer customer);

    /**
     * @param customerId ID to look up
     * @return the customer, or empty if no customer has that ID
     */
    Optional<Customer> findById(String customerId);

    /**
     * @param email lower-cased email
     * @return true if a customer already uses this email
     */
    boolean existsByEmail(String email);

    /**
     * @param phone 10-digit mobile number
     * @return true if a customer already uses this phone number
     */
    boolean existsByPhone(String phone);

    /**
     * @return every customer, oldest first
     */
    List<Customer> findAll();
}
