package com.example.banking.common.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides the {@link Clock} that services use for "now" and "today".
 * <p>
 * Asking an injected clock instead of calling {@code LocalDateTime.now()} directly lets a unit
 * test pass a fixed clock, so rules such as the daily withdrawal limit can be tested for a
 * known date.
 */
@Configuration
public class ClockConfig {

    /**
     * @return the system clock in the server's time zone
     */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
