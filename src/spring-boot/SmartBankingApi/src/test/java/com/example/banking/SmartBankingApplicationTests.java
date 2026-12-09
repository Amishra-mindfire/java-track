package com.example.banking;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Smoke test: fails if the Spring application context cannot start, for example because of a
 * missing bean, a bad property value or an invalid SQL script.
 */
@SpringBootTest
class SmartBankingApplicationTests {

    /** Passes when the whole application context starts successfully. */
    @Test
    void contextLoads() {
    }
}
