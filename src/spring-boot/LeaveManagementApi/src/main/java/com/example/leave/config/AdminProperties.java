package com.example.leave.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The first administrator, from {@code app.admin.*}. Used only while no active administrator exists;
 * after that, administrators manage everyone through the API.
 *
 * @param email    their email and login name; empty to create no one
 * @param password their first password; empty to create no one
 */
@ConfigurationProperties(prefix = "app.admin")
public record AdminProperties(String email, String password) {

    /**
     * @return whether both values were given
     */
    public boolean isComplete() {
        return email != null && !email.isBlank() && password != null && !password.isBlank();
    }

    /** Keeps the password out of the log. */
    @Override
    public String toString() {
        return "AdminProperties[email=" + email + ", password=****]";
    }
}
