package com.example.banking.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

/**
 * End-to-end tests of the REST API through MockMvc: real controllers, validation, services,
 * exception handler and an in-memory database, without starting a network server.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BankingApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void registrationNormalisesInputAndReturns201() throws Exception {
        String suffix = uniqueSuffix();
        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName": "  Anita   Sharma ", "email": " Anita%s@Example.COM",
                         "phone": "%s", "dateOfBirth": "1995-04-23"}
                        """.formatted(suffix, uniquePhone())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/customers/CUST")))
                .andExpect(jsonPath("$.fullName").value("Anita Sharma"))
                .andExpect(jsonPath("$.email").value("anita" + suffix + "@example.com"));
    }

    @Test
    void invalidRegistrationReturns400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName": "Anita99", "email": "anita@", "phone": "12345", "dateOfBirth": "2999-01-01"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.phone").exists())
                .andExpect(jsonPath("$.errors.dateOfBirth").value("Date of birth must be in the past"));
    }

    @Test
    void underageRegistrationIsRefusedByTheServiceWith422() throws Exception {
        mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName": "Young Person", "email": "young%s@example.com", "phone": "%s",
                         "dateOfBirth": "2015-01-01"}
                        """.formatted(uniqueSuffix(), uniquePhone())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Not eligible"));
    }

    @Test
    void accountLifecycleFromPendingToActiveWithRulesEnforced() throws Exception {
        String customerId = registerCustomer();

        String account = JsonPath.read(asCustomer(customerId, post("/api/accounts"), """
                        {"accountType": "SAVINGS"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_INITIAL_DEPOSIT"))
                .andExpect(jsonPath("$.balance").value(0.00))
                .andReturn().getResponse().getContentAsString(), "$.accountNumber");

        // A pending account cannot be used yet.
        asCustomer(customerId, post("/api/accounts/" + account + "/deposit"), "{\"amount\": 500}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("pending its initial deposit")));

        // The initial deposit must reach the savings minimum of 2,000.
        asCustomer(customerId, post("/api/accounts/" + account + "/initial-deposit"), "{\"amount\": 1500}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("at least ₹2,000.00")));

        asCustomer(customerId, post("/api/accounts/" + account + "/initial-deposit"), "{\"amount\": 2500}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        // Withdrawing 1,000 would leave 1,500, below the minimum.
        asCustomer(customerId, post("/api/accounts/" + account + "/withdraw"), "{\"amount\": 1000}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.title").value("Minimum balance required"))
                .andExpect(jsonPath("$.instance").value("/api/accounts/" + account + "/withdraw"));

        // History shows both failed attempts and the successful deposit, newest first.
        mvc.perform(get("/api/accounts/" + account + "/transactions").header("X-Customer-Id", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].status").value("FAILED"))
                .andExpect(jsonPath("$[0].type").value("WITHDRAWAL"));
    }

    @Test
    void anotherCustomersAccountIsForbidden() throws Exception {
        String owner = registerCustomer();
        String stranger = registerCustomer();
        String account = JsonPath.read(asCustomer(owner, post("/api/accounts"), "{\"accountType\": \"CURRENT\"}")
                .andReturn().getResponse().getContentAsString(), "$.accountNumber");

        mvc.perform(get("/api/accounts/" + account).header("X-Customer-Id", stranger))
                .andExpect(status().isForbidden());
    }

    @Test
    void malformedAccountNumberAndBodyReturn400() throws Exception {
        String customerId = registerCustomer();

        mvc.perform(get("/api/accounts/12345").header("X-Customer-Id", customerId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.accountNumber").value(containsString("SB followed by 8 digits")));

        asCustomer(customerId, post("/api/accounts"), "{\"accountType\": \"GOLD\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed request"));

        asCustomer(customerId, post("/api/accounts/SB00000001/deposit"), "{\"amount\": 10.555}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    private String registerCustomer() throws Exception {
        String body = mvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName": "Test Customer", "email": "user%s@example.com", "phone": "%s",
                         "dateOfBirth": "1990-01-01"}
                        """.formatted(uniqueSuffix(), uniquePhone())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.customerId");
    }

    private ResultActions asCustomer(String customerId,
                                     org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                                     String json) throws Exception {
        return mvc.perform(request.header("X-Customer-Id", customerId)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String uniqueSuffix() {
        return Long.toString(System.nanoTime());
    }

    private static String uniquePhone() {
        return "9" + ThreadLocalRandom.current().nextLong(100_000_000L, 1_000_000_000L);
    }
}
