package com.example.leave.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.IllegalTransactionStateException;

import com.example.leave.entity.Employee;
import com.example.leave.entity.LeaveRequest;
import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;
import com.example.leave.mapper.LeaveRequestMapper;
import com.example.leave.repository.LeaveBalanceRepository;
import com.example.leave.service.LeaveBalanceService;

/**
 * Tests the transactions and locks of the leave workflow with real commits and real threads.
 */
class LeaveTransactionTest extends CommittedLeaveTest {

    @Autowired
    private LeaveBalanceService balanceService;

    @Autowired
    private LeaveBalanceRepository balanceRepository;

    /** The real mapper, wrapped so that one test can make the last step of an approval fail. */
    @MockitoSpyBean
    private LeaveRequestMapper mapper;

    @Test
    void daysAlreadyTakenAreGivenBackWhenTheApprovalFails() {
        Long id = applyForAWeek();
        // Building the response is the last step: the days are already taken and the request approved.
        doThrow(new IllegalStateException("simulated failure")).when(mapper).toResponse(any());

        assertThatThrownBy(() -> leaveService.approve(id, null, meera)).hasMessage("simulated failure");

        LeaveRequest afterwards = requestRepository.findById(id).orElseThrow();
        assertThat(afterwards.getStatus()).isEqualTo(LeaveStatus.PENDING);
        assertThat(afterwards.getDecidedAt()).isNull();
        // The row that was written is gone again.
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
        Long id = applyForAWeek();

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
}
