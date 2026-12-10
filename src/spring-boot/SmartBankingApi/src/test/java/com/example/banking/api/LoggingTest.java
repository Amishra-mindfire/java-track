package com.example.banking.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

/**
 * Checks the logging behaviour through the real application: correlation IDs, the user in the
 * MDC, audit entries for money movements and logins, and that passwords never reach the log.
 * <p>
 * {@link OutputCaptureExtension} records everything written to the console while a test runs.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class LoggingTest {

    private static final String PASSWORD = "Secret@123";
    private static final String UUID_PATTERN = "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$";

    @Autowired
    private MockMvc mvc;

    @Test
    void everyResponseCarriesARequestIdAndASafeClientIdIsReused() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(header().string("X-Request-Id", matchesPattern(UUID_PATTERN)));

        mvc.perform(get("/actuator/health").header("X-Request-Id", "checkout-42"))
                .andExpect(header().string("X-Request-Id", "checkout-42"));

        // Spaces and symbols could be used to forge log lines, so such an ID is replaced.
        mvc.perform(get("/actuator/health").header("X-Request-Id", "fake] [user=admin"))
                .andExpect(header().string("X-Request-Id", matchesPattern(UUID_PATTERN)));
    }

    @Test
    void requestSummaryShowsRequestIdUserAndStatus(CapturedOutput output) throws Exception {
        String email = "log" + System.nanoTime() + "@example.com";
        register(email);
        String token = login(email);

        mvc.perform(get("/api/accounts").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header("X-Request-Id", "trace-accounts-1"))
                .andExpect(status().isOk());

        assertThat(output).contains("[trace-accounts-1] [" + email + "]")
                .contains("GET /api/accounts -> 200 in");
    }

    @Test
    void moneyMovementsAndLoginsAreAuditedAndPasswordsAreNeverLogged(CapturedOutput output) throws Exception {
        String email = "audit" + System.nanoTime() + "@example.com";
        register(email);
        String token = login(email);
        String account = JsonPath.read(mvc.perform(post("/api/accounts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"accountType\": \"SAVINGS\"}"))
                .andReturn().getResponse().getContentAsString(), "$.accountNumber");

        mvc.perform(post("/api/accounts/" + account + "/initial-deposit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 1000}"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post("/api/accounts/" + account + "/initial-deposit")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 2500}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"Wrong@999\"}".formatted(email)))
                .andExpect(status().isUnauthorized());

        assertThat(output)
                .contains("AUDIT", "REGISTER customer=CUST", "LOGIN_SUCCESS user=" + email)
                .contains("ACCOUNT_OPENED account=" + account)
                .contains("INITIAL_DEPOSIT", "to=" + account + " amount=1000 status=FAILED")
                .contains("to=" + account + " amount=2500 status=SUCCESS")
                .contains("LOGIN_FAILED user=" + email + " reason=wrong-password")
                .doesNotContain(PASSWORD)
                .doesNotContain("Wrong@999");
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName": "Log Tester", "email": "%s", "phone": "%s",
                         "dateOfBirth": "1990-01-01", "password": "%s"}
                        """.formatted(email, "9" + ThreadLocalRandom.current().nextLong(100_000_000L, 1_000_000_000L),
                        PASSWORD)))
                .andExpect(status().isCreated());
    }

    private String login(String email) throws Exception {
        return JsonPath.read(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
    }
}
