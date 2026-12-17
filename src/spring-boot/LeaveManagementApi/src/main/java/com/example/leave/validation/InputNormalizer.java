package com.example.leave.validation;

import java.util.Locale;

/**
 * Brings text from clients into one form before it is validated and stored, so that
 * {@code " Asha@Example.com"} and {@code "asha@example.com"} are the same email, and
 * {@code "Human  Resources"} does not become a second department.
 */
public final class InputNormalizer {

    private InputNormalizer() {
        // static methods only
    }

    /**
     * Removes spaces at both ends and reduces any run of spaces, tabs or line breaks to one space.
     *
     * @param text the input; may be null
     * @return the cleaned text, or null for null
     */
    public static String text(String text) {
        return text == null ? null : text.strip().replaceAll("\\s+", " ");
    }

    /**
     * Removes spaces at both ends and converts to lower case. {@link Locale#ROOT} gives the same
     * result on every server, whatever its language.
     *
     * @param email the input; may be null
     * @return the cleaned email, or null for null
     */
    public static String email(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
