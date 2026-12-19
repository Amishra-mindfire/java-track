package com.example.leave.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.example.leave.controller.EmployeeController;
import com.example.leave.dto.EmployeeResponse;
import com.example.leave.dto.PageResponse;
import com.example.leave.entity.EmployeeStatus;
import com.example.leave.entity.Role;
import com.example.leave.service.EmployeeService;
import com.example.leave.support.ControllerTestConfig;
import com.example.leave.support.TestTokens;

/**
 * Tests which role may call which employee endpoint. Every combination is one line of the table below;
 * a refused call must not reach the service at all. Ownership (whose data) is tested on the service and
 * end to end.
 */
@WebMvcTest(EmployeeController.class)
@Import(ControllerTestConfig.class)
@ActiveProfiles("test")
class AuthorizationTest {

    private static final EmployeeResponse ASHA = new EmployeeResponse(5L, "Asha", "Rao", "asha@example.com",
            "Engineering", "Developer", LocalDate.of(2024, 4, 1), EmployeeStatus.ACTIVE, Role.EMPLOYEE, null);
    private static final String DETAILS = """
            {"firstName": "Asha", "lastName": "Rao", "email": "asha@example.com", "department": "Engineering",
             "designation": "Developer", "joiningDate": "2024-04-01"}""";
    private static final String CREATE = "{\"employee\": " + DETAILS
            + ", \"role\": \"EMPLOYEE\", \"password\": \"Welcome@2027\"}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TestTokens tokens;

    @MockitoBean
    private EmployeeService employeeService;

    @BeforeEach
    void answerEveryCall() {
        when(employeeService.create(any())).thenReturn(ASHA);
        when(employeeService.get(anyLong(), any())).thenReturn(ASHA);
        when(employeeService.list(any(), any(), any())).thenReturn(new PageResponse<>(List.of(ASHA), 0, 20, 1, 1));
        when(employeeService.update(anyLong(), any())).thenReturn(ASHA);
        when(employeeService.changeRole(anyLong(), any(), any())).thenReturn(ASHA);
    }

    @ParameterizedTest(name = "{0} {1} {2} -> {3}")
    @CsvSource(delimiter = '|', textBlock = """
            ADMIN    | POST   | /api/employees        | 201
            ADMIN    | GET    | /api/employees        | 200
            ADMIN    | GET    | /api/employees/5      | 200
            ADMIN    | PUT    | /api/employees/5      | 200
            ADMIN    | PUT    | /api/employees/5/role | 200
            ADMIN    | DELETE | /api/employees/5      | 204
            ADMIN    | GET    | /api/employees/me     | 200
            MANAGER  | GET    | /api/employees        | 200
            MANAGER  | GET    | /api/employees/5      | 200
            MANAGER  | GET    | /api/employees/me     | 200
            EMPLOYEE | GET    | /api/employees/5      | 200
            EMPLOYEE | GET    | /api/employees/me     | 200
            """)
    void allowedCalls(Role role, HttpMethod method, String path, int expectedStatus) throws Exception {
        mvc.perform(call(role, method, path)).andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "{0} {1} {2} -> 403")
    @CsvSource(delimiter = '|', textBlock = """
            MANAGER  | POST   | /api/employees
            MANAGER  | PUT    | /api/employees/5
            MANAGER  | PUT    | /api/employees/5/role
            MANAGER  | DELETE | /api/employees/5
            EMPLOYEE | POST   | /api/employees
            EMPLOYEE | GET    | /api/employees
            EMPLOYEE | PUT    | /api/employees/5
            EMPLOYEE | PUT    | /api/employees/5/role
            EMPLOYEE | DELETE | /api/employees/5
            """)
    void refusedCallsNeverReachTheService(Role role, HttpMethod method, String path) throws Exception {
        mvc.perform(call(role, method, path))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Access denied"))
                .andExpect(jsonPath("$.detail").value("You are not allowed to do this."));
        verifyNoInteractions(employeeService);
    }

    private MockHttpServletRequestBuilder call(Role role, HttpMethod method, String path) {
        String body = path.endsWith("/role") ? "{\"role\": \"MANAGER\"}" : method == HttpMethod.POST ? CREATE : DETAILS;
        return request(method, path).with(tokens.as(99L, role)).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
