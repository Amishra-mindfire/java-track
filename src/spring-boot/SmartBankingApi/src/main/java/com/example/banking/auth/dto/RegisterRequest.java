package com.example.banking.auth.dto;

import java.time.LocalDate;

import com.example.banking.common.validation.InputNormalizer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of a registration request: the customer's details plus the password for their login.
 * <p>
 * The annotations check the <em>format</em> of each field; Spring runs them when the controller
 * parameter is marked {@code @Valid}. Business rules (minimum age, unique email and phone) are
 * checked later by {@code CustomerService}. The compact constructor tidies the raw text first,
 * because Jackson calls it while reading the JSON, before validation runs.
 *
 * @param fullName    letters, spaces, dots, apostrophes and hyphens; 2 to 50 characters
 * @param email       a valid email address; also the login name
 * @param phone       10-digit Indian mobile number starting with 6, 7, 8 or 9
 * @param dateOfBirth date of birth in ISO format, e.g. {@code 1995-04-23}
 * @param password    8 to 64 characters with an upper-case letter, a lower-case letter, a digit and a symbol
 */
public record RegisterRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 50, message = "Full name must be between 2 and 50 characters")
        @Pattern(regexp = "^[A-Za-z]+(?:(?:[.] ?|[ '-])[A-Za-z]+)*[.]?$",
                message = "Full name can contain only letters, spaces, dots, apostrophes and hyphens")
        String fullName,

        @NotBlank(message = "Email is required")
        @Size(max = 254, message = "Email cannot be longer than 254 characters")
        @Email(message = "Email must be a valid email address")
        // @Email alone accepts "name@host"; this also requires a dot and a 2+ letter domain ending.
        @Pattern(regexp = "^[a-z0-9._%+-]+@[a-z0-9-]+(?:[.][a-z0-9-]+)*[.][a-z]{2,}$",
                message = "Email must be a valid email address, e.g. name@example.com")
        String email,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^[6-9]\\d{9}$",
                message = "Phone number must be a 10-digit mobile number starting with 6, 7, 8 or 9")
        String phone,

        @NotNull(message = "Date of birth is required")
        @Past(message = "Date of birth must be in the past")
        LocalDate dateOfBirth,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 64, message = "Password must be between 8 and 64 characters")
        @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).*$",
                message = "Password must contain an upper-case letter, a lower-case letter, a digit and a symbol")
        String password) {

    /**
     * Normalises the raw text: collapses spaces in the name, lower-cases the email, trims the phone.
     *
     * @param fullName    full name as typed
     * @param email       email as typed
     * @param phone       phone number as typed
     * @param dateOfBirth date of birth
     * @param password    password as typed (left unchanged)
     */
    public RegisterRequest {
        fullName = InputNormalizer.collapseSpaces(fullName);
        email = InputNormalizer.trimLower(email);
        phone = InputNormalizer.trim(phone);
    }

    /** Leaves the password out, so it never ends up in a log line. */
    @Override
    public String toString() {
        return "RegisterRequest[fullName=" + fullName + ", email=" + email + ", phone=" + phone
                + ", dateOfBirth=" + dateOfBirth + ", password=***]";
    }
}
