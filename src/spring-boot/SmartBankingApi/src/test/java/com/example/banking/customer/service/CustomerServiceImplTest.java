package com.example.banking.customer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import com.example.banking.common.security.Caller;
import com.example.banking.common.security.Role;
import com.example.banking.customer.exception.CustomerNotEligibleException;
import com.example.banking.customer.exception.CustomerNotFoundException;
import com.example.banking.customer.exception.DuplicateCustomerException;
import com.example.banking.customer.model.Customer;
import com.example.banking.customer.repository.CustomerRepository;

/**
 * Unit tests for the registration and visibility rules in {@link CustomerServiceImpl}.
 */
class CustomerServiceImplTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-12-09T10:00:00Z"), ZoneId.of("Asia/Kolkata"));

    private CustomerRepository repository;
    private CustomerServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(CustomerRepository.class);
        service = new CustomerServiceImpl(repository, FIXED_CLOCK);
        when(repository.nextCustomerId()).thenReturn("CUST0001");
    }

    @Test
    void personUnder18CannotRegister() {
        LocalDate oneDayShortOf18 = LocalDate.of(2008, 12, 10);

        assertThatThrownBy(() -> service.register("Anita Sharma", "anita@example.com", "9876543210", oneDayShortOf18))
                .isInstanceOf(CustomerNotEligibleException.class);
        verify(repository, never()).insert(any());
    }

    @Test
    void personTurning18TodayCanRegister() {
        Customer customer = service.register("Anita Sharma", "anita@example.com", "9876543210",
                LocalDate.of(2008, 12, 9));

        assertThat(customer.customerId()).isEqualTo("CUST0001");
        verify(repository).insert(customer);
    }

    @Test
    void duplicateEmailIsRefused() {
        when(repository.existsByEmail("anita@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register("Anita Sharma", "anita@example.com", "9876543210",
                LocalDate.of(1990, 1, 1)))
                .isInstanceOf(DuplicateCustomerException.class)
                .hasMessageContaining("email");
    }

    @Test
    void duplicateCaughtByDatabaseBecomesDuplicateCustomerException() {
        doThrow(new DuplicateKeyException("uk_customers_email")).when(repository).insert(any());

        assertThatThrownBy(() -> service.register("Anita Sharma", "anita@example.com", "9876543210",
                LocalDate.of(1990, 1, 1)))
                .isInstanceOf(DuplicateCustomerException.class);
    }

    @Test
    void customerCannotSeeAnotherCustomersProfile() {
        Caller other = new Caller("ravi@example.com", "CUST0002", Role.CUSTOMER);

        assertThatThrownBy(() -> service.getCustomer(other, "CUST0001"))
                .isInstanceOf(CustomerNotFoundException.class);
        verify(repository, never()).findById(any());
    }

    @Test
    void adminCanSeeAnyProfile() {
        Customer stored = new Customer("CUST0001", "Anita Sharma", "anita@example.com", "9876543210",
                LocalDate.of(1990, 1, 1), null);
        when(repository.findById("CUST0001")).thenReturn(Optional.of(stored));

        Caller admin = new Caller("admin@bank.example", null, Role.ADMIN);
        assertThat(service.getCustomer(admin, "CUST0001")).isEqualTo(stored);
    }
}
