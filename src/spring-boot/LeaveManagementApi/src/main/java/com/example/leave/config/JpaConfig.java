package com.example.leave.config;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Turns on JPA auditing, which fills in the {@code createdAt} and {@code updatedAt} columns.
 */
@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "auditingTime")
public class JpaConfig {

    /**
     * Makes auditing use the application's clock, so timestamps are in the configured time zone and
     * a test can fix them.
     *
     * @param clock the application's clock
     * @return supplies the time written to the audit columns
     */
    @Bean
    public DateTimeProvider auditingTime(Clock clock) {
        return () -> Optional.of(LocalDateTime.now(clock));
    }
}
