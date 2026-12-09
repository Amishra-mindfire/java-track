package com.example.banking.auth.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Security settings, read from the {@code banking.security.*} properties. The application refuses
 * to start if any is missing.
 *
 * @param jwtSecret     base64-encoded HMAC key of at least 256 bits that signs and verifies tokens
 * @param tokenValidity how long a token is valid after login, e.g. {@code 30m}
 * @param issuer        value of the token's {@code iss} claim; tokens from another issuer are rejected
 * @param adminEmail    login name of the staff user created at startup
 * @param adminPassword password of that staff user
 */
@Validated
@ConfigurationProperties(prefix = "banking.security")
public record SecurityProperties(
        @NotBlank String jwtSecret,
        @NotNull Duration tokenValidity,
        @NotBlank String issuer,
        @NotBlank @Email String adminEmail,
        @NotBlank String adminPassword) {

    /** Hides the secret and the admin password if this object is ever logged. */
    @Override
    public String toString() {
        return "SecurityProperties[tokenValidity=" + tokenValidity + ", issuer=" + issuer
                + ", adminEmail=" + adminEmail + ", jwtSecret=***, adminPassword=***]";
    }
}
