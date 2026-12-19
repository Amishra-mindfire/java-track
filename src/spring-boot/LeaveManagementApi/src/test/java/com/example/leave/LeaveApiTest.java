package com.example.leave;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave.entity.Role;
import com.example.leave.repository.EmployeeRepository;
import com.example.leave.repository.UserAccountRepository;
import com.example.leave.support.TestPeople;
import com.jayway.jsonpath.JsonPath;

/**
 * Tests the whole leave workflow through the API, with everything real. Asha reports to Meera, and Ravi
 * is a colleague in another team. The leave is always next year, so the tests do not depend on today.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LeaveApiTest {

    private static final int YEAR = LocalDate.now().getYear() + 1;
    /** The first Monday of March next year, and that week's Friday. */
    private static final LocalDate MONDAY = LocalDate.of(YEAR, 3, 1).with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY));
    private static final LocalDate FRIDAY = MONDAY.plusDays(4);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private TestPeople people;

    private RequestPostProcessor asha;
    private RequestPostProcessor meera;
    private RequestPostProcessor ravi;
    private long ashaId;

    @BeforeEach
    void createTheTeam() throws Exception {
        people = new TestPeople(mvc, employeeRepository, userAccountRepository, passwordEncoder);
        long meeraId = people.create("Meera", Role.MANAGER, null);
        ashaId = people.create("Asha", Role.EMPLOYEE, meeraId);
        people.create("Ravi", Role.MANAGER, null);
        asha = people.logIn("Asha");
        meera = people.logIn("Meera");
        ravi = people.logIn("Ravi");
    }

    @Test
    void approvedLeaveUsesDaysAndCancellingItGivesThemBack() throws Exception {
        int id = createdId(apply(asha, "CASUAL", MONDAY, FRIDAY)
                .andExpect(jsonPath("$.status").value("PENDING")).andExpect(jsonPath("$.workingDays").value(5)));
        casualBalance(asha).andExpect(jsonPath("$[0].usedDays").value(0)).andExpect(jsonPath("$[0].pendingDays").value(5))
                .andExpect(jsonPath("$[0].availableDays").value(7));

        // Ravi manages another team; Asha cannot approve her own leave.
        mvc.perform(post("/api/leave-requests/{id}/approve", id).with(ravi)).andExpect(status().isForbidden());
        mvc.perform(post("/api/leave-requests/{id}/approve", id).with(asha)).andExpect(status().isForbidden());

        mvc.perform(json(post("/api/leave-requests/{id}/approve", id).with(meera), "{\"comment\": \"Enjoy\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.decidedBy.name").value("Meera Rao"));
        casualBalance(asha).andExpect(jsonPath("$[0].usedDays").value(5)).andExpect(jsonPath("$[0].pendingDays").value(0));
        mvc.perform(post("/api/leave-requests/{id}/approve", id).with(meera)).andExpect(status().isConflict());

        mvc.perform(post("/api/leave-requests/{id}/cancel", id).with(asha))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        casualBalance(asha).andExpect(jsonPath("$[0].usedDays").value(0)).andExpect(jsonPath("$[0].availableDays").value(12));
    }

    @Test
    void rejectedLeaveLeavesTheBalanceAloneAndCannotBeChanged() throws Exception {
        int id = createdId(apply(asha, "SICK", MONDAY, MONDAY));

        mvc.perform(json(post("/api/leave-requests/{id}/reject", id).with(meera), "{\"comment\": \"Team offsite\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.decisionComment").value("Team offsite"));

        mvc.perform(json(put("/api/leave-requests/{id}", id).with(asha), body("SICK", MONDAY, MONDAY)))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/leave-requests/{id}", id).with(asha)).andExpect(status().isConflict());
        mvc.perform(get("/api/employees/{id}/leave-balances", ashaId).with(meera).param("year", "" + YEAR))
                .andExpect(jsonPath("$[1].leaveType").value("SICK")).andExpect(jsonPath("$[1].usedDays").value(0));
    }

    @Test
    void overlappingAndTooLongLeaveIsRefused() throws Exception {
        createdId(apply(asha, "CASUAL", MONDAY, FRIDAY));

        apply(asha, "SICK", FRIDAY, FRIDAY.plusDays(3)).andExpect(status().isConflict());
        // 12 casual days a year, 5 already asked for: 10 more is too many.
        apply(asha, "CASUAL", MONDAY.plusWeeks(2), MONDAY.plusWeeks(2).plusDays(11))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Not enough CASUAL leave: 7 days available, 10 requested."));
    }

    @Test
    void aPendingRequestCanBeChangedOrDeletedByItsOwnerOnly() throws Exception {
        int id = createdId(apply(asha, "CASUAL", MONDAY, FRIDAY));

        mvc.perform(json(put("/api/leave-requests/{id}", id).with(asha), body("CASUAL", MONDAY, MONDAY.plusDays(1))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.workingDays").value(2));
        mvc.perform(delete("/api/leave-requests/{id}", id).with(meera)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/leave-requests/{id}", id).with(asha)).andExpect(status().isNoContent());
        mvc.perform(get("/api/leave-requests/{id}", id).with(asha)).andExpect(status().isNotFound());
    }

    @Test
    void listsShowEachRoleTheirOwnScope() throws Exception {
        createdId(apply(asha, "CASUAL", MONDAY, FRIDAY));
        createdId(apply(ravi, "EARNED", MONDAY, MONDAY));

        mvc.perform(get("/api/leave-requests").with(meera).param("status", "PENDING"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].employee.name").value("Asha Rao"));
        mvc.perform(get("/api/leave-requests").with(ravi)).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].leaveType").value("EARNED"));
        mvc.perform(get("/api/leave-requests").with(people.asAdmin())).andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void deactivatingAnEmployeeCancelsTheirPendingLeave() throws Exception {
        int id = createdId(apply(asha, "CASUAL", MONDAY, FRIDAY));

        mvc.perform(delete("/api/employees/{id}", ashaId).with(people.asAdmin())).andExpect(status().isNoContent());

        mvc.perform(get("/api/leave-requests/{id}", id).with(meera)).andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    private ResultActions apply(RequestPostProcessor user, String type, LocalDate start, LocalDate end)
            throws Exception {
        return mvc.perform(json(post("/api/leave-requests").with(user), body(type, start, end)));
    }

    /** The user's own balances for next year; the casual balance is the first. */
    private ResultActions casualBalance(RequestPostProcessor user) throws Exception {
        return mvc.perform(get("/api/employees/me/leave-balances").with(user).param("year", "" + YEAR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].leaveType").value("CASUAL"))
                .andExpect(jsonPath("$[0].totalDays").value(12));
    }

    private static int createdId(ResultActions result) throws Exception {
        String json = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private static String body(String type, LocalDate start, LocalDate end) {
        return """
                {"leaveType": "%s", "startDate": "%s", "endDate": "%s", "reason": "Family function"}"""
                .formatted(type, start, end);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
