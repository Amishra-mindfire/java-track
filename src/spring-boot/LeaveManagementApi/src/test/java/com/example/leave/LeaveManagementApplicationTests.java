package com.example.leave;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Smoke test: fails if the application cannot start, for example because a bean is missing, a
 * configuration value is invalid, a migration has an error or an entity does not match its table.
 */
@SpringBootTest
@ActiveProfiles("test")
class LeaveManagementApplicationTests {

    /** Passes when the complete application context starts. */
    @Test
    void contextLoads() {
    }
}
