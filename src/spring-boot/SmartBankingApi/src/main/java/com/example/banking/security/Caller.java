package com.example.banking.security;

import com.example.banking.model.Role;

/**
 * The user making the current request, as the service layer sees it.
 * <p>
 * Services receive a {@code Caller} instead of reading the security framework themselves.
 * That keeps business code independent of how the user was authenticated, and lets unit tests
 * simply create a caller.
 *
 * @param username   login name (the email address)
 * @param customerId the customer profile this user owns, or {@code null} for staff users
 * @param role       what the user is allowed to do
 */
public record Caller(String username, String customerId, Role role) {

    /**
     * @return true if the caller is bank staff
     */
    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    /**
     * @param ownerCustomerId the customer who owns a resource
     * @return true if this caller is that customer
     */
    public boolean owns(String ownerCustomerId) {
        return customerId != null && customerId.equals(ownerCustomerId);
    }
}
