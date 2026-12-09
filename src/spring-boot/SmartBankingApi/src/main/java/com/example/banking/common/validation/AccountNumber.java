package com.example.banking.common.validation;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.RECORD_COMPONENT;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Format check for an account number: {@code SB} followed by exactly 8 digits, e.g. {@code SB00000001}.
 * <p>
 * This is a <em>composed constraint</em>: it bundles {@code @NotBlank} and {@code @Pattern} under one
 * name, so request bodies and path variables use {@code @AccountNumber} instead of repeating the same
 * regular expression and message in many places. {@code @ReportAsSingleViolation} reports one clear
 * message instead of one per inner constraint.
 */
@NotBlank
@Pattern(regexp = "^SB\\d{8}$")
@ReportAsSingleViolation
@Constraint(validatedBy = {})
@Documented
@Target({FIELD, PARAMETER, RECORD_COMPONENT})
@Retention(RUNTIME)
public @interface AccountNumber {

    /** @return the error message shown when the value is not a valid account number */
    String message() default "Account number must be SB followed by 8 digits, e.g. SB00000001";

    /** @return validation groups (required by Bean Validation, unused here) */
    Class<?>[] groups() default {};

    /** @return extra metadata (required by Bean Validation, unused here) */
    Class<? extends Payload>[] payload() default {};
}
