/**
 * Account module: opening accounts, the account lifecycle
 * ({@code PENDING_INITIAL_DEPOSIT -> ACTIVE -> FROZEN / CLOSED}) and ownership checks.
 * <p>
 * Depends on the customer module (an account belongs to a customer). Money movements live in
 * the transaction module, which uses this module's repository through {@code AccountService}.
 */
package com.example.banking.account;
