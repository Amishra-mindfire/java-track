package com.example.banking.customer.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.banking.common.security.Caller;
import com.example.banking.customer.dto.CustomerResponse;
import com.example.banking.customer.service.CustomerService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * REST endpoints for customer profiles under {@code /api/customers}. Registration lives in
 * {@code AuthController}, because it also creates the login.
 * <p>
 * The controller's job in MVC is only HTTP: read the request, call the service, and turn the
 * result into a response DTO and status code. {@code @PreAuthorize} states the role each endpoint
 * needs; Spring Security checks it before the method runs and answers 403 if it fails.
 */
@RestController
@RequestMapping("/api/customers")
@Tag(name = "2. Customers", description = "Customer profiles")
public class CustomerController {

    private final CustomerService customerService;

    /**
     * @param customerService business operations on customers
     */
    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    /**
     * @param caller the logged-in customer
     * @return the caller's own profile
     */
    @GetMapping("/me")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Get my profile")
    public CustomerResponse me(Caller caller) {
        return CustomerResponse.from(customerService.getCustomer(caller, caller.customerId()));
    }

    /**
     * @param caller     the logged-in user
     * @param customerId profile to read; customers may only read their own, staff any
     * @return the profile
     */
    @GetMapping("/{customerId}")
    @Operation(summary = "Get a customer profile (own profile, or any for staff)")
    public CustomerResponse getCustomer(Caller caller, @PathVariable String customerId) {
        return CustomerResponse.from(customerService.getCustomer(caller, customerId));
    }

    /**
     * Staff-only listing of every customer.
     *
     * @return all customers, oldest first
     */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List all customers (staff only)")
    public List<CustomerResponse> getAllCustomers() {
        return customerService.getAllCustomers().stream().map(CustomerResponse::from).toList();
    }
}
