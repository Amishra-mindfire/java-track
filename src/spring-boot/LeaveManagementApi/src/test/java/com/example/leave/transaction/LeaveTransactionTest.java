package com.example.leave.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.IllegalTransactionStateException;

import com.example.leave.dto.LeaveRequestRequest;
import com.example.leave.entity.Employee;
import com.example.leave.entity.LeaveRequest;
import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;
import com.example.leave.entity.Role;
import com.example.leave.repository.EmployeeRepository;
import com.example.leave.repository.LeaveBalanceRepository;
import com.example.leave.repository.LeaveRequestRepository;
import com.example.leave.security.AuthenticatedUser;
import com.example.leave.service.LeaveBalanceService;
import com.example.leave.service.LeaveRequestService;

/**
 * Tests the transactions and locks of the leave workflow with real commits and real threads, which a test
 * that rolls itself back cannot show. Everything a test creates is deleted afterwards.
 */
@SpringBootTest
@ActiveProfiles("test")
class LeaveTransactionTest {

    private static final int YEAR = LocalDate.now().getYear() + 1;
    private static final LocalDate FIRST_MONDAY =
            LocalDate.of(YEAR, 2, 1).with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY));

    @Autowired
    private LeaveRequestService leaveService;

    @Autowired
    private LeaveBalanceService balanceService;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private LeaveRequestRepository requestRepository;

    /** The real repository, wrapped so that one test can make a single call fail. */
    @MockitoSpyBean
    private LeaveBalanceRepository balanceRepository;

    @Autowired
    private JdbcTemplate jdbc;

    private final List<Long> created = new ArrayList<>();
    private AuthenticatedUser asha;
    private AuthenticatedUser meera;
    private AuthenticatedUser admin;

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
        String ids = created.stream().map(String::valueOf).reduce((a, b) -> a + "," + b).orElseThrow();
        jdbc.update("DELETE FROM leave_requests WHERE employee_id IN (" + ids + ")");
        jdbc.update("DELETE FROM leave_balances WHERE employee_id IN (" + ids + ")");
        jdbc.update("UPDATE employees SET manager_id = NULL WHERE id IN (" + ids + ")");
        jdbc.update("DELETE FROM employees WHERE id IN (" + ids + ")");
    }

    @Test
    void approvalIsUndoneWhenTheBalanceCannotBeSaved() {
        Long id = leaveService.apply(request(FIRST_MONDAY, FIRST_MONDAY.plusDays(4)), asha).id();
        // The request is approved in memory first; then saving the balance fails.
        doThrow(new IllegalStateException("simulated database failure")).when(balanceRepository).save(any());

        assertThatThrownBy(() -> leaveService.approve(id, null, meera)).hasMessage("simulated database failure");

        LeaveRequest afterwards = requestRepository.findById(id).orElseThrow();
        assertThat(afterwards.getStatus()).isEqualTo(LeaveStatus.PENDING);
        assertThat(afterwards.getDecidedAt()).isNull();
        assertThat(balanceRepository.findByEmployeeIdAndLeaveTypeAndLeaveYear(asha.employeeId(),
                LeaveType.CASUAL, YEAR)).isEmpty();
    }

    @Test
    void balancesCannotBeChangedOutsideATransaction() {
        Employee employee = employeeRepository.findById(asha.employeeId()).orElseThrow();

        // Propagation.MANDATORY: without the caller's transaction there would be no lock either.
        assertThatThrownBy(() -> balanceService.deduct(employee, LeaveType.CASUAL, YEAR, 1))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void parallelApplicationsCannotTakeMoreDaysThanTheBalanceHas() throws Exception {
        // Four requests of 5 days each, in different weeks, sent at the same moment. With 12 casual days
        // only two fit; without the lock, all four could read "12 available" before any was saved.
        Map<String, Integer> outcomes = runAtOnce(4, week -> leaveService.apply(
                request(FIRST_MONDAY.plusWeeks(week), FIRST_MONDAY.plusWeeks(week).plusDays(4)), asha));

        assertThat(outcomes).containsEntry("ok", 2).containsEntry("BusinessRuleException", 2);
        assertThat(balanceService.availableDays(employeeRepository.findById(asha.employeeId()).orElseThrow(),
                LeaveType.CASUAL, YEAR, null)).isEqualTo(2);
    }

    @Test
    void parallelApprovalsTakeTheDaysOnlyOnce() throws Exception {
        Long id = leaveService.apply(request(FIRST_MONDAY, FIRST_MONDAY.plusDays(4)), asha).id();

        Map<String, Integer> outcomes = runAtOnce(2, i -> leaveService.approve(id, null, i == 0 ? meera : admin));

        assertThat(outcomes).containsEntry("ok", 1).containsEntry("ConflictException", 1);
        assertThat(balanceRepository.findByEmployeeIdAndLeaveTypeAndLeaveYear(asha.employeeId(), LeaveType.CASUAL,
                YEAR).orElseThrow().getUsedDays()).isEqualTo(5);
    }

    /** One call made by several threads that all start at the same moment. */
    private interface Call {
        Object run(int index) throws Exception;
    }

    /** Counts the results by outcome: "ok", or the simple name of the exception. */
    private static Map<String, Integer> runAtOnce(int threads, Call call) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<String>> results = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                int index = i;
                Callable<String> task = () -> {
                    start.await();
                    try {
                        call.run(index);
                        return "ok";
                    } catch (RuntimeException ex) {
                        return ex.getClass().getSimpleName();
                    }
                };
                results.add(pool.submit(task));
            }
            start.countDown();
            Map<String, Integer> outcomes = new TreeMap<>();
            for (Future<String> result : results) {
                outcomes.merge(result.get(), 1, Integer::sum);
            }
            return outcomes;
        } finally {
            pool.shutdownNow();
        }
    }

    private Employee save(String firstName, String emailName, Role role, Employee manager) {
        Employee employee = new Employee(firstName, "Rao", emailName + "@example.com", "Engineering", "Developer",
                LocalDate.of(2024, 4, 1), manager);
        employee.changeRole(role);
        employee = employeeRepository.save(employee);
        created.add(employee.getId());
        return employee;
    }

    private static LeaveRequestRequest request(LocalDate start, LocalDate end) {
        return new LeaveRequestRequest(LeaveType.CASUAL, start, end, "Family function");
    }
}
