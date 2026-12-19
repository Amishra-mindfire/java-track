package com.example.leave.config;

import java.time.Duration;
import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Settings for the login tokens, from {@code app.security.*}.
 *
 * @param jwtSecret     base64 key that signs and checks tokens; at least 32 bytes, as HS256 requires
 * @param tokenValidity how long a token stays valid
 * @param issuer        name written into each token and required when it comes back
 */
@Validated
@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(@NotBlank String jwtSecret, @NotNull Duration tokenValidity,
                                 @NotBlank String issuer) {

    private static final int MIN_KEY_BYTES = 32;

    /** Checks the key at startup, so a weak key stops the application before it can sign anything. */
    public SecurityProperties {
        if (jwtSecret != null && !jwtSecret.isBlank()) {
            byte[] key;
            try {
                key = Base64.getDecoder().decode(jwtSecret);
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("JWT_SECRET must be base64 encoded", ex);
            }
            if (key.length < MIN_KEY_BYTES) {
                throw new IllegalArgumentException("JWT_SECRET must be at least " + MIN_KEY_BYTES + " bytes");
            }
        }
    }

    /**
     * @return the key for signing and checking tokens with HMAC-SHA256
     */
    public SecretKey secretKey() {
        return new SecretKeySpec(Base64.getDecoder().decode(jwtSecret), "HmacSHA256");
    }
}
