package com.example.leave.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.validation.BindValidationException;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Tests that {@link AppProperties} are bound and validated at startup. The context runner starts a
 * minimal context containing only these classes, so wrong settings can be tried quickly.
 */
class AppPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(TestConfig.class);

    @Test
    void clockUsesTheConfiguredTimeZone() {
        runner.withPropertyValues("app.time-zone=Asia/Tokyo").run(context ->
                assertThat(context.getBean(Clock.class).getZone()).isEqualTo(ZoneId.of("Asia/Tokyo")));
    }

    @Test
    void startupFailsWhenTheTimeZoneIsMissing() {
        // Without app.* settings the record is still validated, so @NotNull reports the gap.
        runner.run(context -> assertThat(context.getStartupFailure())
                .hasRootCauseInstanceOf(BindValidationException.class)
                .hasStackTraceContaining("timeZone"));
    }

    @Test
    void startupFailsWhenTheTimeZoneDoesNotExist() {
        runner.withPropertyValues("app.time-zone=Asia/Nowhere").run(context ->
                assertThat(context.getStartupFailure()).hasStackTraceContaining("Asia/Nowhere"));
    }

    /** The only beans these tests need. */
    @Configuration
    @EnableConfigurationProperties(AppProperties.class)
    @Import(ClockConfig.class)
    static class TestConfig {
    }
}
