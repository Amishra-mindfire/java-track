package com.example.leave.transaction;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.example.leave.dto.LeaveRequestRequest;
import com.example.leave.entity.Employee;
import com.example.leave.entity.LeaveType;
import com.example.leave.entity.Role;
import com.example.leave.repository.EmployeeRepository;
import com.example.leave.repository.LeaveRequestRepository;
import com.example.leave.security.AuthenticatedUser;
import com.example.leave.service.LeaveRequestService;

/**
 * Setup for tests that need real commits and threads, which a test that rolls itself back cannot show.
 * Asha reports to Meera, and there is an administrator. All of it is deleted after each test.
 */
@SpringBootTest
@ActiveProfiles("test")
abstract class CommittedLeaveTest {

    static final int YEAR = LocalDate.now().getYear() + 1;
    static final LocalDate FIRST_MONDAY =
            LocalDate.of(YEAR, 2, 1).with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY));

    @Autowired
    LeaveRequestService leaveService;

    @Autowired
    EmployeeRepository employeeRepository;

    @Autowired
    LeaveRequestRepository requestRepository;

    /** Replaces the mail server: these tests commit, so approvals really do send emails. */
    @MockitoBean
    JavaMailSender mailSender;

    @Autowired
    private JdbcTemplate jdbc;

    private final List<Long> created = new ArrayList<>();
    AuthenticatedUser asha;
    AuthenticatedUser meera;
    AuthenticatedUser admin;

    @BeforeEach
    void createTheTeam() {
        String run = Long.toString(System.nanoTime());
        Employee manager = save("Meera", "meera" + run, Role.MANAGER, null);
        Employee employee = save("Asha", "asha" + run, Role.EMPLOYEE, manager);
        Employee administrator = save("Admin", "admin" + run, Role.ADMIN, null);
        meera = new AuthenticatedUser(manager.getId(), Role.MANAGER);
        asha = new AuthenticatedUser(employee.getId(), Role.EMPLOYEE);
        admin = new AuthenticatedUser(administrator.getId(), Role.ADMIN);
    }

    @AfterEach
    void deleteWhatTheTestCreated() {
        String ids = created.stream().map(String::valueOf).collect(Collectors.joining(","));
        jdbc.update("DELETE FROM leave_requests WHERE employee_id IN (" + ids + ")");
        jdbc.update("DELETE FROM leave_balances WHERE employee_id IN (" + ids + ")");
        jdbc.update("UPDATE employees SET manager_id = NULL WHERE id IN (" + ids + ")");
        jdbc.update("DELETE FROM employees WHERE id IN (" + ids + ")");
    }

    /** A request for casual leave in the given period. */
    static LeaveRequestRequest request(LocalDate start, LocalDate end) {
        return new LeaveRequestRequest(LeaveType.CASUAL, start, end, "Family function");
    }

    /** Asha applies for the first week; returns the ID of the pending request. */
    Long applyForAWeek() {
        return leaveService.apply(request(FIRST_MONDAY, FIRST_MONDAY.plusDays(4)), asha).id();
    }

    private Employee save(String firstName, String emailName, Role role, Employee manager) {
        Employee employee = new Employee(firstName, "Rao", emailName + "@example.com", "Engineering", "Developer",
                LocalDate.of(2024, 4, 1), manager);
        employee.changeRole(role);
        employee = employeeRepository.save(employee);
        created.add(employee.getId());
        return employee;
    }
}
