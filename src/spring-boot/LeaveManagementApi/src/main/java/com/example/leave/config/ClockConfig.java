package com.example.leave.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides the {@link Clock} that the application asks for the current date and time.
 * <p>
 * Leave rules depend on "today". With an injected clock, a unit test can fix the date and check
 * those rules exactly, which is impossible when code calls {@code LocalDate.now()} directly.
 */
@Configuration
public class ClockConfig {

    /**
     * Creates the clock in the configured time zone rather than the server's own, so the date is
     * right for employees even if the server runs in another region.
     *
     * @param properties application settings holding the time zone
     * @return the system clock in that time zone
     */
    @Bean
    public Clock clock(AppProperties properties) {
        return Clock.system(properties.timeZone());
    }
}
