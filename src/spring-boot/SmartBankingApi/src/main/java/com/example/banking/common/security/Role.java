package com.example.banking.common.security;

/**
 * What a logged-in user is allowed to do.
 */
public enum Role {

    /** A bank customer: manages only their own profile and accounts. */
    CUSTOMER,

    /** Bank staff: can view every customer and account and freeze or unfreeze accounts. */
    ADMIN
}
