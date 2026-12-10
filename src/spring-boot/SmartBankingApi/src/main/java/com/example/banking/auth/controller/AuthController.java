package com.example.banking.auth.controller;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.banking.auth.dto.LoginRequest;
import com.example.banking.auth.dto.RegisterRequest;
import com.example.banking.auth.dto.TokenResponse;
import com.example.banking.auth.service.AuthService;
import com.example.banking.customer.dto.CustomerResponse;
import com.example.banking.customer.model.Customer;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;

/**
 * Public endpoints for registration and login; the only API endpoints that need no token.
 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "1. Authentication", description = "Register and log in; no token needed")
// An empty @SecurityRequirements marks these endpoints as public in the documentation.
@SecurityRequirements
public class AuthController {

    private final AuthService authService;

    /**
     * @param authService registration and login logic
     */
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Registers a customer and their login.
     *
     * @param request customer details and password; format-checked by {@code @Valid}
     * @return 201 Created with the new customer (never the password)
     */
    @PostMapping("/register")
    @Operation(summary = "Register a customer and their login")
    public ResponseEntity<CustomerResponse> register(@Valid @RequestBody RegisterRequest request) {
        Customer customer = authService.register(request);
        return ResponseEntity.created(URI.create("/api/customers/" + customer.customerId()))
                .body(CustomerResponse.from(customer));
    }

    /**
     * Logs in and returns a token to send with every other request.
     *
     * @param request email and password
     * @return the signed token
     */
    @PostMapping("/login")
    @Operation(summary = "Log in and get an access token (valid 30 minutes)")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request.email(), request.password());
    }
}
