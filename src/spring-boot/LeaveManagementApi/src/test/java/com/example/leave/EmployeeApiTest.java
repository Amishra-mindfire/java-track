package com.example.leave;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave.entity.Employee;
import com.example.leave.entity.Role;
import com.example.leave.entity.UserAccount;
import com.example.leave.repository.EmployeeRepository;
import com.example.leave.repository.UserAccountRepository;
import com.jayway.jsonpath.JsonPath;

/**
 * Tests the employee endpoints with everything real: controller, service, repository and database.
 * Each test logs in as an administrator first. {@code @Transactional} undoes each test's changes at the end.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EmployeeApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    /** Adds the token of an administrator who logged in through the API. */
    private RequestPostProcessor admin;

    @BeforeEach
    void logInAsAdmin() throws Exception {
        Employee employee = new Employee("Admin", "User", "admin@example.com", "Administration", "Administrator",
                LocalDate.of(2020, 1, 1), null);
        employee.changeRole(Role.ADMIN);
        userAccountRepository.save(new UserAccount(employeeRepository.save(employee),
                passwordEncoder.encode("Admin@12345")));

        String json = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"admin@example.com\", \"password\": \"Admin@12345\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(json, "$.accessToken");
        admin = request -> {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            return request;
        };
    }

    @Test
    void anEmployeeCanBeCreatedFoundChangedAndDeactivated() throws Exception {
        int manager = create("Meera", "meera@example.com", null);
        int asha = create("Asha", "asha@example.com", manager);

        mvc.perform(get("/api/employees").with(admin).param("managerId", "" + manager).param("search", "ASHA R"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(asha))
                .andExpect(jsonPath("$.content[0].manager.name").value("Meera Rao"));

        // Meera cannot leave while Asha reports to her, nor report to Asha.
        mvc.perform(delete("/api/employees/{id}", manager).with(admin)).andExpect(status().isUnprocessableContent());
        mvc.perform(withBody(put("/api/employees/{id}", manager).with(admin), "Meera", "meera@example.com", asha, false))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(withBody(put("/api/employees/{id}", asha).with(admin), "Asha", "asha.new@example.com", null, false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("asha.new@example.com"))
                .andExpect(jsonPath("$.manager").isEmpty());
        mvc.perform(delete("/api/employees/{id}", manager).with(admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/employees/{id}", manager).with(admin)).andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test
    void theSameEmailInOtherLettersIsRefused() throws Exception {
        create("Asha", "asha@example.com", null);

        mvc.perform(withBody(post("/api/employees").with(admin), "Other", "ASHA@Example.com", null, true))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This email is already in use."));
    }

    private int create(String firstName, String email, Integer managerId) throws Exception {
        String json = mvc.perform(withBody(post("/api/employees").with(admin), firstName, email, managerId, true))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    /** Adds an employee's details; for creating, wrapped together with a role and a password. */
    private static MockHttpServletRequestBuilder withBody(MockHttpServletRequestBuilder request, String firstName,
                                                          String email, Integer managerId, boolean create) {
        String details = """
                {"firstName": "%s", "lastName": "Rao", "email": "%s", "department": "Engineering",
                 "designation": "Developer", "joiningDate": "2024-04-01", "managerId": %s}"""
                .formatted(firstName, email, managerId);
        String body = create
                ? "{\"employee\": " + details + ", \"role\": \"MANAGER\", \"password\": \"Welcome@2027\"}"
                : details;
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
