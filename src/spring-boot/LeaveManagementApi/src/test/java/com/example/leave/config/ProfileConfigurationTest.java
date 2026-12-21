package com.example.leave.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.core.env.StandardEnvironment;

/**
 * Tests which settings each profile ends up with. Only the configuration files are loaded, not the
 * application, so the QA and PROD files can be checked without their servers or credentials.
 */
class ProfileConfigurationTest {

    private static final String APP_LOG_LEVEL = "logging.level.com.example.leave";
    private static final String HEALTH_DETAILS = "management.endpoint.health.show-details";

    @Test
    void devIsUsedWhenNoProfileIsChosen() {
        StandardEnvironment environment = load();

        assertThat(environment.getDefaultProfiles()).containsExactly("dev");
        assertThat(environment.getProperty(APP_LOG_LEVEL)).isEqualTo("DEBUG");
        assertThat(environment.getProperty(HEALTH_DETAILS)).isEqualTo("always");
    }

    @Test
    void prodLogsLessThanQa() {
        assertThat(load("qa").getProperty(APP_LOG_LEVEL)).isEqualTo("DEBUG");
        assertThat(load("prod").getProperty(APP_LOG_LEVEL)).isEqualTo("INFO");
        assertThat(load("prod").getProperty("logging.level.root")).isEqualTo("WARN");
    }

    @ParameterizedTest
    @ValueSource(strings = {"qa", "prod"})
    void serverProfilesHideHealthDetailsAndLogToAFile(String profile) {
        StandardEnvironment environment = load(profile);

        assertThat(environment.getProperty(HEALTH_DETAILS)).isEqualTo("never");
        assertThat(environment.getProperty("logging.file.name")).isNotBlank();
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev", "qa", "prod"})
    void everyProfileInheritsTheSharedSettings(String profile) {
        StandardEnvironment environment = load(profile);

        assertThat(environment.getProperty("spring.application.name")).isEqualTo("leave-management-api");
        assertThat(environment.getProperty("management.endpoints.web.exposure.include")).isEqualTo("health");
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev", "qa", "prod"})
    void everyProfileSendsEmailsToMailpitOnThisMachine(String profile) {
        StandardEnvironment environment = load(profile);

        assertThat(environment.getProperty("spring.mail.host")).isEqualTo("localhost");
        assertThat(environment.getProperty("spring.mail.port")).isEqualTo("1025");
    }

    @Test
    void onlyProdHidesTheApiDocumentation() {
        assertThat(load("prod").getProperty("springdoc.api-docs.enabled")).isEqualTo("false");
        assertThat(load("prod").getProperty("springdoc.swagger-ui.enabled")).isEqualTo("false");
        assertThat(load("dev").getProperty("springdoc.api-docs.enabled")).isNull();
        assertThat(load("qa").getProperty("springdoc.api-docs.enabled")).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev", "qa", "prod"})
    void noProfileContainsADatabasePassword(String profile) {
        assertRequiresVariable(load(profile), "spring.datasource.password", "DB_PASSWORD");
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev", "qa", "prod"})
    void noProfileContainsATokenKey(String profile) {
        assertRequiresVariable(load(profile), "app.security.jwt-secret", "JWT_SECRET");
    }

    @ParameterizedTest
    @ValueSource(strings = {"qa", "prod"})
    void serverProfilesHaveNoDefaultDatabase(String profile) {
        StandardEnvironment environment = load(profile);

        assertRequiresVariable(environment, "spring.datasource.url", "DB_URL");
        assertRequiresVariable(environment, "spring.datasource.username", "DB_USERNAME");
    }

    /** Checks that a setting cannot be read until the environment variable is set, and that the error names it. */
    private static void assertRequiresVariable(StandardEnvironment environment, String property, String variable) {
        assertThatThrownBy(() -> environment.getProperty(property)).hasMessageContaining("'" + variable + "'");
    }

    /**
     * Loads application.yml and the files of the given profiles the same way Spring Boot does.
     *
     * @param profiles active profiles; none means the default profile applies
     * @return the resulting settings
     */
    private static StandardEnvironment load(String... profiles) {
        StandardEnvironment environment = new StandardEnvironment();
        // Ignore this machine's environment variables, so the tests give the same result everywhere.
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        ConfigDataEnvironmentPostProcessor.applyTo(environment, null, null, profiles);
        return environment;
    }
}
