package com.example.banking.auth.service;

import com.example.banking.auth.dto.RegisterRequest;
import com.example.banking.auth.dto.TokenResponse;
import com.example.banking.customer.model.Customer;

/**
 * Registration and login.
 */
public interface AuthService {

    /**
     * Creates a customer profile and its login in one database transaction, so there is never a
     * customer without a login or a login without a customer.
     *
     * @param request the customer's details and password, already format-checked
     * @return the new customer
     */
    Customer register(RegisterRequest request);

    /**
     * Checks the email and password and issues a token.
     *
     * @param email    login name
     * @param password the password as typed
     * @return the signed token
     * @throws com.example.banking.auth.exception.InvalidCredentialsException if either is wrong
     */
    TokenResponse login(String email, String password);
}
