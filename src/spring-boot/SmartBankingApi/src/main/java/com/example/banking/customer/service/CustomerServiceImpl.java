package com.example.banking.customer.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.banking.common.security.Caller;
import com.example.banking.customer.exception.CustomerNotEligibleException;
import com.example.banking.customer.exception.CustomerNotFoundException;
import com.example.banking.customer.exception.DuplicateCustomerException;
import com.example.banking.customer.model.Customer;
import com.example.banking.customer.repository.CustomerRepository;

/**
 * Default {@link CustomerService}, backed by {@link CustomerRepository}.
 * <p>
 * {@code @Service} registers the class as a bean. Dependencies arrive through the constructor,
 * so they are final and the class can be unit-tested with plain {@code new}.
 */
@Service
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;
    private final Clock clock;

    /**
     * @param customerRepository customer storage
     * @param clock              source of "today" for the age check
     */
    public CustomerServiceImpl(CustomerRepository customerRepository, Clock clock) {
        this.customerRepository = customerRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Customer register(String fullName, String email, String phone, LocalDate dateOfBirth) {
        requireAdult(dateOfBirth);
        if (customerRepository.existsByEmail(email)) {
            throw new DuplicateCustomerException("email", email);
        }
        if (customerRepository.existsByPhone(phone)) {
            throw new DuplicateCustomerException("phone", phone);
        }

        Customer customer = new Customer(customerRepository.nextCustomerId(), fullName, email, phone,
                dateOfBirth, LocalDateTime.now(clock));
        try {
            customerRepository.insert(customer);
        } catch (DuplicateKeyException ex) {
            // Two registrations with the same email passed the checks above at the same moment;
            // the database's unique constraint caught the second one.
            throw new DuplicateCustomerException("email or phone", email + " / " + phone);
        }
        return customer;
    }

    @Override
    @Transactional(readOnly = true)
    public Customer getCustomer(Caller caller, String customerId) {
        if (!caller.isAdmin() && !caller.owns(customerId)) {
            throw new CustomerNotFoundException(customerId);
        }
        return customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));
    }

    @Override
    @Transactional(readOnly = true)
    public void requireExists(String customerId) {
        if (customerRepository.findById(customerId).isEmpty()) {
            throw new CustomerNotFoundException(customerId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Customer> getAllCustomers() {
        return customerRepository.findAll();
    }

    /**
     * Business rule: only adults can open a relationship with the bank. Whether the date is a real
     * past date is a format question already checked by the controller layer.
     */
    private void requireAdult(LocalDate dateOfBirth) {
        int age = Period.between(dateOfBirth, LocalDate.now(clock)).getYears();
        if (age < MINIMUM_AGE) {
            throw new CustomerNotEligibleException(
                    "A customer must be at least " + MINIMUM_AGE + " years old.");
        }
    }
}
