package com.example.leave.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.leave.config.LeaveProperties;
import com.example.leave.dto.LeaveBalanceResponse;
import com.example.leave.entity.Employee;
import com.example.leave.entity.LeaveBalance;
import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;
import com.example.leave.entity.Role;
import com.example.leave.exception.ForbiddenException;
import com.example.leave.repository.EmployeeRepository;
import com.example.leave.repository.LeaveBalanceRepository;
import com.example.leave.repository.LeaveRequestRepository;
import com.example.leave.security.AuthenticatedUser;

/**
 * Unit tests for {@link LeaveBalanceServiceImpl}, with mocked repositories. The settings and the clock
 * have no behaviour to fake, so real ones are passed in with {@code @Spy}.
 */
@ExtendWith(MockitoExtension.class)
class LeaveBalanceServiceImplTest {

    private static final AuthenticatedUser ASHA = new AuthenticatedUser(5L, Role.EMPLOYEE);

    @Mock
    private LeaveBalanceRepository balanceRepository;

    @Mock
    private LeaveRequestRepository requestRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Spy
    private LeaveProperties properties = new LeaveProperties(
            Map.of(LeaveType.CASUAL, 12, LeaveType.SICK, 10, LeaveType.EARNED, 15));

    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2027-03-01T06:00:00Z"), ZoneId.of("Asia/Kolkata"));

    @InjectMocks
    private LeaveBalanceServiceImpl service;

    private final Employee asha = employee();

    @Test
    void unusedYearShowsTheEntitlementWithoutSavingAnything() {
        when(employeeRepository.findById(5L)).thenReturn(Optional.of(asha));

        assertThat(service.getBalances(5L, null, ASHA)).containsExactly(
                new LeaveBalanceResponse(LeaveType.CASUAL, 2027, 12, 0, 0, 12),
                new LeaveBalanceResponse(LeaveType.SICK, 2027, 10, 0, 0, 10),
                new LeaveBalanceResponse(LeaveType.EARNED, 2027, 15, 0, 0, 15));
    }

    @Test
    void availableDaysLeaveOutUsedAndPendingDays() {
        LeaveBalance casual = new LeaveBalance(asha, LeaveType.CASUAL, 2027, 12);
        casual.deduct(4);
        when(balanceRepository.findByEmployeeIdAndLeaveTypeAndLeaveYear(5L, LeaveType.CASUAL, 2027))
                .thenReturn(Optional.of(casual));
        when(requestRepository.sumWorkingDays(eq(5L), eq(LeaveType.CASUAL), eq(LeaveStatus.PENDING),
                eq(LocalDate.of(2027, 1, 1)), eq(LocalDate.of(2027, 12, 31)), isNull())).thenReturn(3L);

        assertThat(service.availableDays(asha, LeaveType.CASUAL, 2027, null)).isEqualTo(5);
    }

    @Test
    void otherEmployeesCannotSeeTheBalances() {
        when(employeeRepository.findById(5L)).thenReturn(Optional.of(asha));

        assertThatThrownBy(() -> service.getBalances(5L, 2027, new AuthenticatedUser(6L, Role.EMPLOYEE)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void deductCreatesTheBalanceOnFirstUse() {
        when(balanceRepository.findByEmployeeIdAndLeaveTypeAndLeaveYear(5L, LeaveType.SICK, 2027))
                .thenReturn(Optional.empty());

        service.deduct(asha, LeaveType.SICK, 2027, 2);

        ArgumentCaptor<LeaveBalance> saved = ArgumentCaptor.forClass(LeaveBalance.class);
        verify(balanceRepository).save(saved.capture());
        assertThat(saved.getValue().getTotalDays()).isEqualTo(10);
        assertThat(saved.getValue().getUsedDays()).isEqualTo(2);
    }

    @Test
    void restoreGivesDaysBack() {
        LeaveBalance sick = new LeaveBalance(asha, LeaveType.SICK, 2027, 10);
        sick.deduct(3);
        when(balanceRepository.findByEmployeeIdAndLeaveTypeAndLeaveYear(5L, LeaveType.SICK, 2027))
                .thenReturn(Optional.of(sick));

        service.restore(asha, LeaveType.SICK, 2027, 3);

        assertThat(sick.getUsedDays()).isZero();
        verify(balanceRepository).save(any());
    }

    @Test
    void aBalanceCanNeverBeOverdrawnOrOverRestored() {
        LeaveBalance sick = new LeaveBalance(asha, LeaveType.SICK, 2027, 10);

        assertThatThrownBy(() -> sick.deduct(11)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> sick.restore(1)).isInstanceOf(IllegalStateException.class);
    }

    private static Employee employee() {
        Employee employee = new Employee("Asha", "Rao", "asha@example.com", "Engineering", "Developer",
                LocalDate.of(2024, 4, 1), null);
        ReflectionTestUtils.setField(employee, "id", 5L);
        return employee;
    }
}
