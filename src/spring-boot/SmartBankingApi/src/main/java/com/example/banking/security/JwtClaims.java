package com.example.banking.security;

/**
 * Names of the custom claims this API puts into its JWTs.
 * <p>
 * The token is written by {@code JwtTokenService} and read by {@code SecurityConfig} (roles to
 * authorities) and {@link CallerArgumentResolver} (the {@link Caller}); keeping the names in one
 * place means the writer and the readers cannot drift apart.
 */
public final class JwtClaims {

    /** The user's roles, e.g. {@code ["CUSTOMER"]}. */
    public static final String ROLES = "roles";

    /** The customer ID of a customer user; absent for staff. */
    public static final String CUSTOMER_ID = "customerId";

    private JwtClaims() {
    }
}
