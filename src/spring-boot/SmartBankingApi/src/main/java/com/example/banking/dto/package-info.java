/**
 * Request and response bodies of the API, as immutable records.
 * <p>
 * Request DTOs carry the Bean Validation rules for the input format and normalise values (trim,
 * lower-case) in their constructors. Response DTOs decide what the client sees, so internal fields
 * such as password hashes never leave the server.
 * <p>
 * Uses: {@code model}, {@code validation}.
 */
package com.example.banking.dto;
