package com.example.leave.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave.config.LeaveProperties;
import com.example.leave.dto.LeaveBalanceResponse;
import com.example.leave.entity.Employee;
import com.example.leave.entity.LeaveBalance;
import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;
import com.example.leave.exception.ForbiddenException;
import com.example.leave.exception.ResourceNotFoundException;
import com.example.leave.repository.EmployeeRepository;
import com.example.leave.repository.LeaveBalanceRepository;
import com.example.leave.repository.LeaveRequestRepository;
import com.example.leave.security.AuthenticatedUser;

/**
 * Default implementation of {@link LeaveBalanceService}.
 */
@Service
@Transactional(readOnly = true)
public class LeaveBalanceServiceImpl implements LeaveBalanceService {

    private final LeaveBalanceRepository balanceRepository;
    private final LeaveRequestRepository requestRepository;
    private final EmployeeRepository employeeRepository;
    private final LeaveProperties properties;
    private final Clock clock;

    /**
     * @param balanceRepository  balances
     * @param requestRepository  requests, to add up the pending days
     * @param employeeRepository employees
     * @param properties         the yearly entitlements
     * @param clock              today's date, for the current year
     */
    public LeaveBalanceServiceImpl(LeaveBalanceRepository balanceRepository, LeaveRequestRepository requestRepository,
                                   EmployeeRepository employeeRepository, LeaveProperties properties, Clock clock) {
        this.balanceRepository = balanceRepository;
        this.requestRepository = requestRepository;
        this.employeeRepository = employeeRepository;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public List<LeaveBalanceResponse> getBalances(Long employeeId, Integer year, AuthenticatedUser user) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
        if (!AccessRules.canView(user, employee)) {
            throw new ForbiddenException("You can see only your own balances and those of your team.");
        }
        int leaveYear = year != null ? year : LocalDate.now(clock).getYear();
        return Arrays.stream(LeaveType.values())
                .map(type -> toResponse(employee, type, leaveYear))
                .toList();
    }

    @Override
    public int availableDays(Employee employee, LeaveType type, int year, Long excludedId) {
        LeaveBalance balance = findOrNew(employee, type, year);
        return balance.getRemainingDays() - pendingDays(employee, type, year, excludedId);
    }

    /** MANDATORY: changing a balance outside the caller's transaction and lock would be unsafe. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void deduct(Employee employee, LeaveType type, int year, int days) {
        LeaveBalance balance = findOrNew(employee, type, year);
        balance.deduct(days);
        balanceRepository.save(balance);
    }

    /** MANDATORY: changing a balance outside the caller's transaction and lock would be unsafe. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void restore(Employee employee, LeaveType type, int year, int days) {
        LeaveBalance balance = findOrNew(employee, type, year);
        balance.restore(days);
        balanceRepository.save(balance);
    }

    private LeaveBalanceResponse toResponse(Employee employee, LeaveType type, int year) {
        LeaveBalance balance = findOrNew(employee, type, year);
        int pending = pendingDays(employee, type, year, null);
        return new LeaveBalanceResponse(type, year, balance.getTotalDays(), balance.getUsedDays(), pending,
                balance.getRemainingDays() - pending);
    }

    /** The saved balance, or an unsaved one with the configured entitlement if none exists yet. */
    private LeaveBalance findOrNew(Employee employee, LeaveType type, int year) {
        return balanceRepository.findByEmployeeIdAndLeaveTypeAndLeaveYear(employee.getId(), type, year)
                .orElseGet(() -> new LeaveBalance(employee, type, year, properties.entitlement(type)));
    }

    private int pendingDays(Employee employee, LeaveType type, int year, Long excludedId) {
        return Math.toIntExact(requestRepository.sumWorkingDays(employee.getId(), type, LeaveStatus.PENDING,
                LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31), excludedId));
    }
}
