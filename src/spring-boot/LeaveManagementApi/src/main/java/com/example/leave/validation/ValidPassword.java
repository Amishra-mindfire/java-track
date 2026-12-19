package com.example.leave.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * A new password must have 8 to 64 characters, at most 72 bytes, and at least one upper-case letter,
 * one lower-case letter, one digit and one other character. Null is accepted, so combine it with
 * {@code @NotBlank}.
 * <p>
 * A custom constraint keeps all password rules in one place; the same rules apply wherever a password
 * is set.
 */
@Documented
@Constraint(validatedBy = PasswordValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPassword {

    /**
     * @return the message for a weak password
     */
    String message() default "Password must have 8 to 64 characters with an upper-case letter, a lower-case "
            + "letter, a digit and a symbol";

    /**
     * @return validation groups; not used
     */
    Class<?>[] groups() default {};

    /**
     * @return extra data for clients of the API; not used
     */
    Class<? extends Payload>[] payload() default {};
}
