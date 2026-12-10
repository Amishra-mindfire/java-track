package com.example.banking.auth.dto;

import com.example.banking.common.validation.InputNormalizer;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of a login request.
 *
 * @param email    login name
 * @param password the user's password
 */
public record LoginRequest(
        @NotBlank(message = "Email is required") String email,
        @NotBlank(message = "Password is required") String password) {

    /**
     * Lower-cases the email so login is not case-sensitive, matching how it was registered.
     *
     * @param email    login name as typed
     * @param password the password as typed
     */
    public LoginRequest {
        email = InputNormalizer.trimLower(email);
    }

    /** Leaves the password out, so it never ends up in a log line. */
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + ", password=***]";
    }
}
