package com.example.banking.customer.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.banking.common.security.Caller;
import com.example.banking.customer.dto.CustomerResponse;
import com.example.banking.customer.dto.RegisterCustomerRequest;
import com.example.banking.customer.model.Customer;
import com.example.banking.customer.service.CustomerService;

import jakarta.validation.Valid;

/**
 * REST endpoints for customer profiles under {@code /api/customers}.
 * <p>
 * The controller's job in MVC is only HTTP: read the request, have its format validated
 * ({@code @Valid}), call the service, and turn the result into a response DTO and status code.
 * It contains no business rules.
 */
@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    /**
     * @param customerService business operations on customers
     */
    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    /**
     * Registers a customer.
     *
     * @param request the customer's details; format-checked by {@code @Valid}
     * @return 201 Created with the new customer and a {@code Location} header
     */
    @PostMapping
    public ResponseEntity<CustomerResponse> register(@Valid @RequestBody RegisterCustomerRequest request) {
        Customer customer = customerService.register(request.fullName(), request.email(), request.phone(),
                request.dateOfBirth());
        return ResponseEntity.created(URI.create("/api/customers/" + customer.customerId()))
                .body(CustomerResponse.from(customer));
    }

    /**
     * @param caller the logged-in customer
     * @return the caller's own profile
     */
    @GetMapping("/me")
    public CustomerResponse me(Caller caller) {
        return CustomerResponse.from(customerService.getCustomer(caller, caller.customerId()));
    }

    /**
     * @param caller     the logged-in user
     * @param customerId profile to read; customers may only read their own
     * @return the profile
     */
    @GetMapping("/{customerId}")
    public CustomerResponse getCustomer(Caller caller, @PathVariable String customerId) {
        return CustomerResponse.from(customerService.getCustomer(caller, customerId));
    }

    /**
     * Staff-only listing of every customer.
     *
     * @return all customers, oldest first
     */
    @GetMapping
    public List<CustomerResponse> getAllCustomers() {
        return customerService.getAllCustomers().stream().map(CustomerResponse::from).toList();
    }
}
