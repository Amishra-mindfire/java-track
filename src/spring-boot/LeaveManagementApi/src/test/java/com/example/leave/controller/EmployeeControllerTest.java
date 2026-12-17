package com.example.leave.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.leave.dto.EmployeeFilter;
import com.example.leave.dto.EmployeeRequest;
import com.example.leave.dto.EmployeeResponse;
import com.example.leave.dto.EmployeeSummary;
import com.example.leave.dto.PageResponse;
import com.example.leave.entity.EmployeeStatus;
import com.example.leave.exception.BusinessRuleException;
import com.example.leave.exception.ResourceNotFoundException;
import com.example.leave.service.EmployeeService;

/**
 * Tests the HTTP side of {@link EmployeeController}: addresses, status codes, JSON and input checks.
 * <p>
 * The service is a mock. {@code @MockitoBean} is used instead of {@code @Mock}, because here Spring
 * creates the controller and must be given the mock as a bean.
 */
@WebMvcTest(EmployeeController.class)
class EmployeeControllerTest {

    private static final LocalDate JOINED = LocalDate.of(2024, 4, 1);
    private static final EmployeeResponse ASHA = new EmployeeResponse(5L, "Asha", "Rao", "asha@example.com",
            "Engineering", "Developer", JOINED, EmployeeStatus.ACTIVE, new EmployeeSummary(1L, "Meera Iyer"));
    private static final String ASHA_JSON = """
            {"firstName": "Asha", "lastName": "Rao", "email": "Asha@Example.com", "department": "Engineering",
             "designation": "Developer", "joiningDate": "2024-04-01", "managerId": 1}""";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private EmployeeService employeeService;

    @Test
    void createReturns201WithLocationAndBody() throws Exception {
        when(employeeService.create(any())).thenReturn(ASHA);

        mvc.perform(post("/api/employees").contentType(MediaType.APPLICATION_JSON).content(ASHA_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/employees/5")))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.joiningDate").value("2024-04-01"))
                .andExpect(jsonPath("$.manager.name").value("Meera Iyer"));

        verify(employeeService).create(new EmployeeRequest("Asha", "Rao", "asha@example.com", "Engineering",
                "Developer", JOINED, 1L));
    }

    @Test
    void invalidInputIsRefusedBeforeItReachesTheService() throws Exception {
        mvc.perform(post("/api/employees").contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName": "Asha", "email": "not-an-email", "managerId": 0}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("Email must be a valid address"))
                .andExpect(jsonPath("$.errors.lastName").value("Last name is required"))
                .andExpect(jsonPath("$.errors.managerId").value("Manager ID must be positive"))
                .andExpect(jsonPath("$.errors.firstName").doesNotExist());

        verifyNoInteractions(employeeService);
    }

    @Test
    void getReturnsTheEmployeeOr404() throws Exception {
        when(employeeService.get(5L)).thenReturn(ASHA);
        when(employeeService.get(6L)).thenThrow(new ResourceNotFoundException("Employee", 6L));

        mvc.perform(get("/api/employees/5")).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("asha@example.com"));
        mvc.perform(get("/api/employees/6")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Employee 6 does not exist."));
        mvc.perform(get("/api/employees/abc")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Parameter 'id' has an invalid value."));
    }

    @Test
    void listPassesFiltersPageAndSortToTheService() throws Exception {
        when(employeeService.list(any(), any())).thenReturn(new PageResponse<>(List.of(ASHA), 2, 10, 21, 3));

        mvc.perform(get("/api/employees").param("department", " Engineering ").param("status", "ACTIVE")
                        .param("managerId", "1").param("search", "asha")
                        .param("page", "2").param("size", "10").param("sort", "joiningDate,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(5))
                .andExpect(jsonPath("$.totalElements").value(21))
                .andExpect(jsonPath("$.totalPages").value(3));

        Pageable pageable = capturePageable(new EmployeeFilter("Engineering", EmployeeStatus.ACTIVE, 1L, "asha"));
        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort()).isEqualTo(Sort.by(Sort.Order.desc("joiningDate"), Sort.Order.asc("id")));
    }

    @Test
    void listHasDefaultsAndALargestPageSize() throws Exception {
        mvc.perform(get("/api/employees")).andExpect(status().isOk());
        Pageable defaults = capturePageable(new EmployeeFilter(null, null, null, null));
        assertThat(defaults.getPageSize()).isEqualTo(20);
        assertThat(defaults.getSort()).isEqualTo(Sort.by("lastName", "firstName", "id"));

        mvc.perform(get("/api/employees").param("size", "5000").param("search", "a")).andExpect(status().isOk());
        assertThat(capturePageable(new EmployeeFilter(null, null, null, "a")).getPageSize()).isEqualTo(100);
    }

    @Test
    void listRefusesUnknownSortFieldsStatusesAndLongSearches() throws Exception {
        mvc.perform(get("/api/employees").param("sort", "passwordHash")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed request"));
        mvc.perform(get("/api/employees").param("status", "RETIRED")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Parameter 'status' has an invalid value."));
        mvc.perform(get("/api/employees").param("search", "x".repeat(101))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.search").exists());

        verifyNoInteractions(employeeService);
    }

    @Test
    void updateReturnsTheChangedEmployee() throws Exception {
        when(employeeService.update(eq(5L), any())).thenReturn(ASHA);

        mvc.perform(put("/api/employees/5").contentType(MediaType.APPLICATION_JSON).content(ASHA_JSON))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(5));
        mvc.perform(put("/api/employees/5").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteReturns204OrTheBrokenRule() throws Exception {
        doThrow(new BusinessRuleException("This employee still manages others."))
                .when(employeeService).deactivate(1L);

        mvc.perform(delete("/api/employees/5")).andExpect(status().isNoContent());
        mvc.perform(delete("/api/employees/1")).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("This employee still manages others."));
        verify(employeeService).deactivate(5L);
    }

    private Pageable capturePageable(EmployeeFilter expectedFilter) {
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(employeeService).list(eq(expectedFilter), pageable.capture());
        return pageable.getValue();
    }
}
