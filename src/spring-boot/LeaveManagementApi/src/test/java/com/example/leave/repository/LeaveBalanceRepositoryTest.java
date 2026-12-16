package com.example.leave.repository;

import static com.example.leave.repository.TestData.employee;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.example.leave.entity.Employee;
import com.example.leave.entity.LeaveBalance;
import com.example.leave.entity.LeaveType;

/**
 * Tests {@link LeaveBalanceRepository} and the constraints of the {@code leave_balances} table.
 */
@RepositoryTest
class LeaveBalanceRepositoryTest {

    @Autowired
    private LeaveBalanceRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    private Employee employee;

    @BeforeEach
    void saveBalancesForTwoYears() {
        employee = entityManager.persist(employee("asha@example.com", null));
        repository.save(new LeaveBalance(employee, LeaveType.SICK, 2026, 10));
        repository.save(new LeaveBalance(employee, LeaveType.CASUAL, 2026, 12));
        repository.saveAndFlush(new LeaveBalance(employee, LeaveType.CASUAL, 2027, 12));
    }

    @Test
    void listsOneYearsBalancesInOrder() {
        assertThat(repository.findByEmployeeIdAndLeaveYearOrderByLeaveType(employee.getId(), 2026))
                .extracting(LeaveBalance::getLeaveType)
                .containsExactly(LeaveType.CASUAL, LeaveType.SICK);
    }

    @Test
    void findsTheBalanceOfOneTypeAndYear() {
        LeaveBalance sick = repository
                .findByEmployeeIdAndLeaveTypeAndLeaveYear(employee.getId(), LeaveType.SICK, 2026).orElseThrow();

        assertThat(sick.getRemainingDays()).isEqualTo(10);
        assertThat(repository.findByEmployeeIdAndLeaveTypeAndLeaveYear(employee.getId(), LeaveType.SICK, 2027))
                .isEmpty();
    }

    @Test
    void theSameBalanceCannotExistTwice() {
        assertThatThrownBy(() ->
                repository.saveAndFlush(new LeaveBalance(employee, LeaveType.SICK, 2026, 5)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theDatabaseRefusesAnOverdrawnOrNegativeBalance() {
        // Plain SQL, to prove that the rule holds even for code that bypasses the application. Spring
        // reports it as different exceptions on MySQL and H2, so the constraint name is checked instead.
        assertThatThrownBy(() -> jdbc.update("UPDATE leave_balances SET used_days = total_days + 1"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ck_leave_balances_days");
        assertThatThrownBy(() -> jdbc.update("UPDATE leave_balances SET used_days = -1"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ck_leave_balances_days");
    }
}
