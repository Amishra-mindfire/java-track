package com.example.banking.common.validation;

import java.util.Locale;

/**
 * Small clean-up helpers that request DTOs apply to raw text before it is validated, so
 * {@code "  Anita   Sharma "} and {@code " Anita@Example.COM"} are stored in one consistent form.
 * Null stays null so that {@code @NotBlank} can report the missing value.
 */
public final class InputNormalizer {

    private InputNormalizer() {
        // static helpers only
    }

    /**
     * @param value raw text
     * @return the text trimmed, or null
     */
    public static String trim(String value) {
        return value == null ? null : value.trim();
    }

    /**
     * @param value raw text such as a name
     * @return the text trimmed with runs of whitespace collapsed to one space, or null
     */
    public static String collapseSpaces(String value) {
        return value == null ? null : value.trim().replaceAll("\\s+", " ");
    }

    /**
     * @param value raw text such as an email address
     * @return the text trimmed and lower-cased, or null
     */
    public static String trimLower(String value) {
        return value == null ? null : value.trim().toLowerCase(Locale.ROOT);
    }
}
