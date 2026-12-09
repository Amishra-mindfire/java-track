package com.example.banking.auth.model;

import java.time.LocalDateTime;

import com.example.banking.common.security.Role;

/**
 * A login account, as stored in the {@code app_users} table.
 *
 * @param username     login name; the customer's email address
 * @param passwordHash BCrypt hash of the password; the password itself is never stored
 * @param role         CUSTOMER or ADMIN
 * @param customerId   the customer profile this login belongs to, or null for staff
 * @param createdAt    when the login was created
 */
public record AppUser(
        String username,
        String passwordHash,
        Role role,
        String customerId,
        LocalDateTime createdAt) {

    /** Leaves the password hash out, so it never ends up in a log line. */
    @Override
    public String toString() {
        return "AppUser[username=" + username + ", role=" + role + ", customerId=" + customerId + "]";
    }
}
