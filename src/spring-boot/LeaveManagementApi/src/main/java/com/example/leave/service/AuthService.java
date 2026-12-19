package com.example.leave.service;

import com.example.leave.dto.LoginRequest;
import com.example.leave.dto.TokenResponse;
import com.example.leave.exception.InvalidCredentialsException;

/**
 * Logging in.
 */
public interface AuthService {

    /**
     * @param request email and password
     * @return a token for the following requests
     * @throws InvalidCredentialsException if the email is unknown, the password is wrong, or the employee
     *                                     has left
     */
    TokenResponse login(LoginRequest request);
}
