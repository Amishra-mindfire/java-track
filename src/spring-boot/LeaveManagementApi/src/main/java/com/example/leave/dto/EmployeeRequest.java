package com.example.leave.dto;

import java.time.LocalDate;

import com.example.leave.validation.InputNormalizer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * An employee's details, sent to create or update them. The status is missing on purpose: it changes
 * only by deactivating the employee.
 * <p>
 * The annotations check the format. Rules that need the database, such as a unique email, are checked
 * by the service.
 *
 * @param firstName   first name
 * @param lastName    last name
 * @param email       email, also used to log in
 * @param department  department name
 * @param designation job title
 * @param joiningDate first working day; may be in the future for someone about to start
 * @param managerId   ID of the manager, or null if an admin approves this employee's leave
 */
public record EmployeeRequest(
        @NotBlank(message = "First name is required")
        @Size(max = 50, message = "First name can have at most 50 characters")
        @Pattern(regexp = NAME, message = "First name can contain only letters, spaces, dots, apostrophes and hyphens")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(max = 50, message = "Last name can have at most 50 characters")
        @Pattern(regexp = NAME, message = "Last name can contain only letters, spaces, dots, apostrophes and hyphens")
        String lastName,

        @NotBlank(message = "Email is required")
        @Size(max = 254, message = "Email can have at most 254 characters")
        @Email(regexp = EMAIL, message = "Email must be a valid address")
        String email,

        @NotBlank(message = "Department is required")
        @Size(max = 50, message = "Department can have at most 50 characters")
        String department,

        @NotBlank(message = "Designation is required")
        @Size(max = 100, message = "Designation can have at most 100 characters")
        String designation,

        @NotNull(message = "Joining date is required")
        LocalDate joiningDate,

        @Positive(message = "Manager ID must be positive")
        Long managerId) {

    /** Letters of any language. An empty value also matches, so it gets only the "required" message. */
    private static final String NAME = "[\\p{L}\\p{M} .'’-]*";

    /** In addition to what {@code @Email} checks: the domain needs a dot. Empty as above. */
    private static final String EMAIL = "|[^@]+@[^@]+\\.[^@.]+";

    /** Cleans up the text first, so that validation sees exactly what would be stored. */
    public EmployeeRequest {
        firstName = InputNormalizer.text(firstName);
        lastName = InputNormalizer.text(lastName);
        email = InputNormalizer.email(email);
        department = InputNormalizer.text(department);
        designation = InputNormalizer.text(designation);
    }
}
