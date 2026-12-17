package com.example.leave;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

/**
 * Tests the employee endpoints with everything real: controller, service, repository and database.
 * {@code @Transactional} undoes each test's changes at the end.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EmployeeApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void anEmployeeCanBeCreatedFoundChangedAndDeactivated() throws Exception {
        int manager = create("Meera", "meera@example.com", null);
        int asha = create("Asha", "asha@example.com", manager);

        mvc.perform(get("/api/employees").param("managerId", "" + manager).param("search", "ASHA R"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(asha))
                .andExpect(jsonPath("$.content[0].manager.name").value("Meera Rao"));

        // Meera cannot leave while Asha reports to her, nor report to Asha.
        mvc.perform(delete("/api/employees/{id}", manager)).andExpect(status().isUnprocessableContent());
        mvc.perform(withBody(put("/api/employees/{id}", manager), "Meera", "meera@example.com", asha))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(withBody(put("/api/employees/{id}", asha), "Asha", "asha.new@example.com", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("asha.new@example.com"))
                .andExpect(jsonPath("$.manager").isEmpty());
        mvc.perform(delete("/api/employees/{id}", manager)).andExpect(status().isNoContent());
        mvc.perform(get("/api/employees/{id}", manager)).andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test
    void theSameEmailInOtherLettersIsRefused() throws Exception {
        create("Asha", "asha@example.com", null);

        mvc.perform(withBody(post("/api/employees"), "Other", "ASHA@Example.com", null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This email is already in use."));
    }

    private int create(String firstName, String email, Integer managerId) throws Exception {
        String json = mvc.perform(withBody(post("/api/employees"), firstName, email, managerId))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private static MockHttpServletRequestBuilder withBody(MockHttpServletRequestBuilder request, String firstName,
                                                          String email, Integer managerId) {
        return request.contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName": "%s", "lastName": "Rao", "email": "%s", "department": "Engineering",
                 "designation": "Developer", "joiningDate": "2024-04-01", "managerId": %s}"""
                .formatted(firstName, email, managerId));
    }
}
