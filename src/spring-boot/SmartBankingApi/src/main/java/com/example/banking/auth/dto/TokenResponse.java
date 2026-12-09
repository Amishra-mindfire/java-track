package com.example.banking.auth.dto;

/**
 * Successful login response.
 *
 * @param accessToken      the signed JWT; send it as {@code Authorization: Bearer <accessToken>}
 * @param tokenType        always {@code Bearer}
 * @param expiresInSeconds seconds until the token expires and a new login is needed
 * @param role             CUSTOMER or ADMIN
 * @param customerId       the customer's ID, or null for staff
 */
public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        String role,
        String customerId) {
}
