package com.example.leave.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.example.leave.dto.EmployeeSummary;
import com.example.leave.dto.LeaveRequestFilter;
import com.example.leave.dto.LeaveRequestRequest;
import com.example.leave.dto.LeaveRequestResponse;
import com.example.leave.dto.PageResponse;
import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;
import com.example.leave.entity.Role;
import com.example.leave.security.AuthenticatedUser;
import com.example.leave.service.LeaveRequestService;
import com.example.leave.support.ControllerTestConfig;
import com.example.leave.support.TestTokens;

/**
 * Tests the HTTP side of {@link LeaveRequestController}, with the service mocked.
 */
@WebMvcTest(LeaveRequestController.class)
@Import(ControllerTestConfig.class)
@ActiveProfiles("test")
class LeaveRequestControllerTest {

    private static final AuthenticatedUser ASHA = new AuthenticatedUser(5L, Role.EMPLOYEE);
    private static final LeaveRequestResponse PENDING = new LeaveRequestResponse(30L, new EmployeeSummary(5L, "Asha Rao"),
            LeaveType.CASUAL, LocalDate.of(2027, 3, 8), LocalDate.of(2027, 3, 12), 5, "Family function",
            LeaveStatus.PENDING, null, null, null, null);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TestTokens tokens;

    @MockitoBean
    private LeaveRequestService service;

    @Test
    void applyReturns201ForTheLoggedInUser() throws Exception {
        when(service.apply(any(), any())).thenReturn(PENDING);

        mvc.perform(post("/api/leave-requests").with(asAsha()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"leaveType": "CASUAL", "startDate": "2027-03-08", "endDate": "2027-03-12",
                         "reason": "  Family   function "}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/leave-requests/30")))
                .andExpect(jsonPath("$.workingDays").value(5))
                .andExpect(jsonPath("$.employee.name").value("Asha Rao"));

        verify(service).apply(new LeaveRequestRequest(LeaveType.CASUAL, LocalDate.of(2027, 3, 8),
                LocalDate.of(2027, 3, 12), "Family function"), ASHA);
    }

    @Test
    void invalidRequestsAreRefusedWithAMessagePerField() throws Exception {
        mvc.perform(post("/api/leave-requests").with(asAsha()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"leaveType": "CASUAL", "startDate": "2027-03-12", "endDate": "2027-03-08", "reason": " "}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.dateRange").value("End date cannot be before start date"))
                .andExpect(jsonPath("$.errors.reason").value("Reason is required"));
        mvc.perform(post("/api/leave-requests").with(asAsha()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"leaveType": "HOLIDAY", "startDate": "2027-03-08", "endDate": "2027-03-08", "reason": "x"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed request"));

        verifyNoInteractions(service);
    }

    @Test
    void listPassesFiltersAndUsesTheNewestFirst() throws Exception {
        when(service.list(any(), any(), any())).thenReturn(new PageResponse<>(List.of(PENDING), 0, 20, 1, 1));

        mvc.perform(get("/api/leave-requests").with(asAsha()).param("status", "PENDING")
                        .param("from", "2027-03-01").param("to", "2027-03-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(30));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(service).list(eq(new LeaveRequestFilter(null, LeaveStatus.PENDING, null, LocalDate.of(2027, 3, 1),
                LocalDate.of(2027, 3, 31))), pageable.capture(), eq(ASHA));
        assertThat(pageable.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("startDate"), Sort.Order.asc("id")));
    }

    @Test
    void listRefusesAnEmptyPeriodAndUnknownSortFields() throws Exception {
        mvc.perform(get("/api/leave-requests").with(asAsha()).param("from", "2027-03-31").param("to", "2027-03-01"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/leave-requests").with(asAsha()).param("sort", "reason"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void deleteReturns204() throws Exception {
        mvc.perform(delete("/api/leave-requests/30").with(asAsha())).andExpect(status().isNoContent());
        verify(service).delete(30L, ASHA);
    }

    @Test
    void approveWorksWithOrWithoutABody() throws Exception {
        when(service.approve(any(), any(), any())).thenReturn(PENDING);
        AuthenticatedUser meera = new AuthenticatedUser(1L, Role.MANAGER);

        mvc.perform(post("/api/leave-requests/30/approve").with(tokens.as(1L, Role.MANAGER)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/leave-requests/30/approve").with(tokens.as(1L, Role.MANAGER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\": \" Enjoy \"}"))
                .andExpect(status().isOk());

        verify(service).approve(30L, null, meera);
        verify(service).approve(30L, "Enjoy", meera);
    }

    @Test
    void rejectNeedsAReasonAndEmployeesCannotDecide() throws Exception {
        mvc.perform(post("/api/leave-requests/30/reject").with(tokens.as(1L, Role.MANAGER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.comment").value("A reason is required to reject a request"));
        mvc.perform(post("/api/leave-requests/30/approve").with(asAsha())).andExpect(status().isForbidden());
        mvc.perform(post("/api/leave-requests/30/reject").with(asAsha()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\": \"No\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void anyRoleCanCancel() throws Exception {
        when(service.cancel(30L, ASHA)).thenReturn(PENDING);

        mvc.perform(post("/api/leave-requests/30/cancel").with(asAsha())).andExpect(status().isOk());
    }

    private RequestPostProcessor asAsha() {
        return tokens.as(5L, Role.EMPLOYEE);
    }
}
