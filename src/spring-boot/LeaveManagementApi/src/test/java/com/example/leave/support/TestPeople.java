package com.example.leave.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.example.leave.entity.Employee;
import com.example.leave.entity.Role;
import com.example.leave.entity.UserAccount;
import com.example.leave.repository.EmployeeRepository;
import com.example.leave.repository.UserAccountRepository;
import com.jayway.jsonpath.JsonPath;

/**
 * Creates employees with logins for end-to-end tests, and logs them in through the real login endpoint.
 * Each person's email is their first name in lower case at example.com.
 */
public class TestPeople {

    /** The password every test person has. */
    public static final String PASSWORD = "Welcome@2027";

    private final MockMvc mvc;
    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final Map<String, RequestPostProcessor> loggedIn = new HashMap<>();

    /**
     * @param mvc                   sends the login requests
     * @param employeeRepository    saves the employees
     * @param userAccountRepository saves their logins
     * @param passwordEncoder       hashes the password
     */
    public TestPeople(MockMvc mvc, EmployeeRepository employeeRepository, UserAccountRepository userAccountRepository,
                      PasswordEncoder passwordEncoder) {
        this.mvc = mvc;
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * @param firstName unique first name; also gives the email
     * @param role      their role
     * @param managerId their manager, or null
     * @return the new employee's ID
     */
    public long create(String firstName, Role role, Long managerId) {
        Employee manager = managerId == null ? null : employeeRepository.findById(managerId).orElseThrow();
        Employee employee = new Employee(firstName, "Rao", email(firstName), "Engineering", "Developer",
                LocalDate.of(2024, 4, 1), manager);
        employee.changeRole(role);
        employee = employeeRepository.save(employee);
        userAccountRepository.save(new UserAccount(employee, passwordEncoder.encode(PASSWORD)));
        return employee.getId();
    }

    /**
     * Logs a person in through {@code /api/auth/login}.
     *
     * @param firstName who
     * @return adds their token to a request
     * @throws Exception if the request cannot be sent
     */
    public RequestPostProcessor logIn(String firstName) throws Exception {
        String json = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email(firstName), PASSWORD)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(json, "$.accessToken");
        RequestPostProcessor withToken = request -> {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            return request;
        };
        loggedIn.put(firstName, withToken);
        return withToken;
    }

    /**
     * @return the token of an administrator, created on first use
     * @throws Exception if the login request cannot be sent
     */
    public RequestPostProcessor asAdmin() throws Exception {
        if (!loggedIn.containsKey("Admin")) {
            create("Admin", Role.ADMIN, null);
            logIn("Admin");
        }
        return loggedIn.get("Admin");
    }

    private static String email(String firstName) {
        return firstName.toLowerCase(Locale.ROOT) + "@example.com";
    }
}
