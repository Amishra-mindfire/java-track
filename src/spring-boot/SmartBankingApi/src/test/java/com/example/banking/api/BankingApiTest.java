package com.example.banking.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.ThreadLocalRandom;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

/**
 * End-to-end tests of the REST API through MockMvc: the real security filter chain, controllers,
 * validation, services, exception handler and an in-memory database, without a network server.
 * Every test logs in through {@code /api/auth/login} and uses the returned JWT.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BankingApiTest {

    private static final String PASSWORD = "Secret@123";

    @Autowired
    private MockMvc mvc;

    /** A registered customer and the token from their login. */
    private record LoggedIn(String customerId, String token) {
    }

    // ---------------------------------------------------------------- registration and login

    @Test
    void registrationNormalisesInputAndNeverReturnsThePassword() throws Exception {
        String suffix = uniqueSuffix();
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName": "  Anita   Sharma ", "email": " Anita%s@Example.COM", "phone": "%s",
                         "dateOfBirth": "1995-04-23", "password": "%s"}
                        """.formatted(suffix, uniquePhone(), PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/customers/CUST")))
                .andExpect(jsonPath("$.fullName").value("Anita Sharma"))
                .andExpect(jsonPath("$.email").value("anita" + suffix + "@example.com"))
                .andExpect(content().string(Matchers.not(containsString(PASSWORD))));
    }

    @Test
    void invalidRegistrationReturns400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName": "Anita99", "email": "anita@", "phone": "12345", "dateOfBirth": "2999-01-01",
                         "password": "weak"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.phone").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.dateOfBirth").value("Date of birth must be in the past"));
    }

    @Test
    void underageRegistrationIsRefusedByTheServiceWith422() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName": "Young Person", "email": "young%s@example.com", "phone": "%s",
                         "dateOfBirth": "2015-01-01", "password": "%s"}
                        """.formatted(uniqueSuffix(), uniquePhone(), PASSWORD)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Not eligible"));
    }

    @Test
    void wrongPasswordIsRejectedWithoutSayingWhichPartWasWrong() throws Exception {
        String email = "login" + uniqueSuffix() + "@example.com";
        register(email);

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email": "%s", "password": "Wrong@123"}""".formatted(email)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Email or password is incorrect."));

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email": "nobody%s@example.com", "password": "Wrong@123"}""".formatted(uniqueSuffix())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Email or password is incorrect."));
    }

    // ---------------------------------------------------------------- security

    @Test
    void requestWithoutTokenIsRejectedWith401ProblemDetail() throws Exception {
        mvc.perform(get("/api/accounts"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.title").value("Not authenticated"));
    }

    @Test
    void tamperedTokenIsRejected() throws Exception {
        LoggedIn user = registerAndLogin();
        // Change one character of the signature: the HMAC no longer matches the claims.
        String token = user.token();
        char last = token.charAt(token.length() - 1);
        String tampered = token.substring(0, token.length() - 1) + (last == 'A' ? 'B' : 'A');

        mvc.perform(get("/api/accounts").header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCannotCallStaffEndpoints() throws Exception {
        LoggedIn user = registerAndLogin();

        mvc.perform(get("/api/customers").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Access denied"));
    }

    @Test
    void adminCanFreezeAndTheCustomerCanNoLongerTransact() throws Exception {
        LoggedIn user = registerAndLogin();
        String account = openActiveSavingsAccount(user, "5000");
        String adminToken = login("admin@smartbank.example", "Admin@Test1");

        mvc.perform(post("/api/accounts/" + account + "/freeze").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FROZEN"));

        perform(user, post("/api/accounts/" + account + "/withdraw"), "{\"amount\": 100}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("frozen")));

        // Staff can view the account, but money movements need the CUSTOMER role.
        mvc.perform(post("/api/accounts/" + account + "/deposit").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 100}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void anotherCustomersAccountIsForbidden() throws Exception {
        LoggedIn owner = registerAndLogin();
        LoggedIn stranger = registerAndLogin();
        String account = JsonPath.read(perform(owner, post("/api/accounts"), "{\"accountType\": \"CURRENT\"}")
                .andReturn().getResponse().getContentAsString(), "$.accountNumber");

        mvc.perform(get("/api/accounts/" + account).header(HttpHeaders.AUTHORIZATION, bearer(stranger)))
                .andExpect(status().isForbidden());
        perform(stranger, post("/api/accounts/" + account + "/withdraw"), "{\"amount\": 100}")
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- banking flow

    @Test
    void accountLifecycleFromPendingToActiveWithRulesEnforced() throws Exception {
        LoggedIn user = registerAndLogin();

        String account = JsonPath.read(perform(user, post("/api/accounts"), "{\"accountType\": \"SAVINGS\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_INITIAL_DEPOSIT"))
                .andExpect(jsonPath("$.balance").value(0.00))
                .andReturn().getResponse().getContentAsString(), "$.accountNumber");

        // A pending account cannot be used yet.
        perform(user, post("/api/accounts/" + account + "/deposit"), "{\"amount\": 500}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("pending its initial deposit")));

        // The initial deposit must reach the savings minimum of 2,000.
        perform(user, post("/api/accounts/" + account + "/initial-deposit"), "{\"amount\": 1500}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("at least ₹2,000.00")));

        perform(user, post("/api/accounts/" + account + "/initial-deposit"), "{\"amount\": 2500}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        // Withdrawing 1,000 would leave 1,500, below the minimum.
        perform(user, post("/api/accounts/" + account + "/withdraw"), "{\"amount\": 1000}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Minimum balance required"))
                .andExpect(jsonPath("$.instance").value("/api/accounts/" + account + "/withdraw"));

        // History shows both failed attempts and the successful deposit, newest first.
        mvc.perform(get("/api/accounts/" + account + "/transactions").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].status").value("FAILED"))
                .andExpect(jsonPath("$[0].type").value("WITHDRAWAL"));
    }

    @Test
    void transferMovesMoneyBetweenCustomers() throws Exception {
        LoggedIn sender = registerAndLogin();
        LoggedIn receiver = registerAndLogin();
        String from = openActiveSavingsAccount(sender, "10000");
        String to = openActiveSavingsAccount(receiver, "3000");

        perform(sender, post("/api/transfers"), """
                {"fromAccount": "%s", "toAccount": "%s", "amount": 2500.50}""".formatted(from, to))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("TRANSFER"));

        mvc.perform(get("/api/accounts/" + to).header(HttpHeaders.AUTHORIZATION, bearer(receiver)))
                .andExpect(jsonPath("$.balance").value(5500.50));
    }

    @Test
    void malformedAccountNumberAndBodyReturn400() throws Exception {
        LoggedIn user = registerAndLogin();

        mvc.perform(get("/api/accounts/12345").header(HttpHeaders.AUTHORIZATION, bearer(user)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.accountNumber").value(containsString("SB followed by 8 digits")));

        perform(user, post("/api/accounts"), "{\"accountType\": \"GOLD\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed request"));

        perform(user, post("/api/accounts/SB00000001/deposit"), "{\"amount\": 10.555}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    // ---------------------------------------------------------------- helpers

    private LoggedIn registerAndLogin() throws Exception {
        String email = "user" + uniqueSuffix() + "@example.com";
        String customerId = register(email);
        return new LoggedIn(customerId, login(email, PASSWORD));
    }

    private String register(String email) throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName": "Test Customer", "email": "%s", "phone": "%s",
                         "dateOfBirth": "1990-01-01", "password": "%s"}
                        """.formatted(email, uniquePhone(), PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.customerId");
    }

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email": "%s", "password": "%s"}""".formatted(email, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private String openActiveSavingsAccount(LoggedIn user, String initialDeposit) throws Exception {
        String account = JsonPath.read(perform(user, post("/api/accounts"), "{\"accountType\": \"SAVINGS\"}")
                .andReturn().getResponse().getContentAsString(), "$.accountNumber");
        perform(user, post("/api/accounts/" + account + "/initial-deposit"), "{\"amount\": " + initialDeposit + "}")
                .andExpect(status().isOk());
        return account;
    }

    private ResultActions perform(LoggedIn user, MockHttpServletRequestBuilder request, String json) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String bearer(LoggedIn user) {
        return "Bearer " + user.token();
    }

    private static String uniqueSuffix() {
        return Long.toString(System.nanoTime());
    }

    private static String uniquePhone() {
        return "9" + ThreadLocalRandom.current().nextLong(100_000_000L, 1_000_000_000L);
    }
}
