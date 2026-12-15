package com.example.leave;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Smoke test: fails if the application cannot start, for example because a bean is missing or a
 * configuration value is invalid.
 */
@SpringBootTest
class LeaveManagementApplicationTests {

    /** Passes when the complete application context starts. */
    @Test
    void contextLoads() {
    }
}
