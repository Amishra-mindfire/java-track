package com.example.leave.dto;

import com.example.leave.validation.InputNormalizer;

import jakarta.validation.constraints.NotBlank;

/**
 * Email and password, sent to log in. Only presence is checked: telling a user that their password has
 * the wrong format would help someone guessing it.
 *
 * @param email    the employee's email
 * @param password their password
 */
public record LoginRequest(
        @NotBlank(message = "Email is required") String email,
        @NotBlank(message = "Password is required") String password) {

    /** Normalises the email the same way it was stored. The password is left exactly as typed. */
    public LoginRequest {
        email = InputNormalizer.email(email);
    }

    /** Keeps the password out of logs and error messages that print this object. */
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + ", password=****]";
    }
}
