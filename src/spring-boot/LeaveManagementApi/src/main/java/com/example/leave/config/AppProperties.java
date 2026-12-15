package com.example.leave.config;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;

/**
 * Typed view of the {@code app.*} settings in {@code application.yml}.
 * <p>
 * Binding settings to a record, instead of reading each one with {@code @Value}, keeps them in one
 * place, converts them to proper types, and makes them immutable. {@code @Validated} checks them
 * at startup, so a missing or misspelt value stops the application immediately rather than failing
 * later in the middle of a request.
 *
 * @param timeZone time zone that decides the current date, e.g. {@code Asia/Kolkata}
 */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(@NotNull ZoneId timeZone) {
}
