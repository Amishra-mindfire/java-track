package com.example.leave.validation;

import java.nio.charset.StandardCharsets;

/**
 * Limits that every password must respect.
 */
public final class PasswordRules {

    /**
     * BCrypt uses only the first 72 bytes and Spring refuses longer input. A character outside English
     * can take up to 4 bytes, so the limit is checked in bytes, not characters.
     */
    public static final int MAX_BYTES = 72;

    private PasswordRules() {
        // static members only
    }

    /**
     * @param password a password; not null
     * @return whether BCrypt can hash it
     */
    public static boolean fitsBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}
