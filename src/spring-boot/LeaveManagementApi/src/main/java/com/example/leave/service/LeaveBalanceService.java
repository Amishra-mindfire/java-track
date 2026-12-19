package com.example.leave.service;

import java.util.List;

import com.example.leave.dto.LeaveBalanceResponse;
import com.example.leave.entity.Employee;
import com.example.leave.entity.LeaveType;
import com.example.leave.exception.ForbiddenException;
import com.example.leave.exception.ResourceNotFoundException;
import com.example.leave.security.AuthenticatedUser;

/**
 * Leave balances: how many days each employee has, has used and has asked for.
 * <p>
 * A balance row is created the first time days are taken from it. Until then the yearly entitlement
 * from the configuration applies, so reading balances never writes to the database.
 */
public interface LeaveBalanceService {

    /**
     * @param employeeId whose balances
     * @param year       calendar year, or null for the current one
     * @param user       the logged-in user
     * @return one balance per leave type
     * @throws ResourceNotFoundException if there is no such employee
     * @throws ForbiddenException        if the user may not see this employee
     */
    List<LeaveBalanceResponse> getBalances(Long employeeId, Integer year, AuthenticatedUser user);

    /**
     * @param employee   whose balance
     * @param type       kind of leave
     * @param year       calendar year
     * @param excludedId a pending request not to count, e.g. the one being edited; may be null
     * @return days that can still be asked for
     */
    int availableDays(Employee employee, LeaveType type, int year, Long excludedId);

    /**
     * Takes days from a balance when leave is approved. The caller must hold the employee's lock.
     *
     * @param employee whose balance
     * @param type     kind of leave
     * @param year     calendar year
     * @param days     days to take
     */
    void deduct(Employee employee, LeaveType type, int year, int days);

    /**
     * Gives days back when approved leave is cancelled. The caller must hold the employee's lock.
     *
     * @param employee whose balance
     * @param type     kind of leave
     * @param year     calendar year
     * @param days     days to give back
     */
    void restore(Employee employee, LeaveType type, int year, int days);
}
