package com.example.leave.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.example.leave.dto.LeaveBalanceResponse;
import com.example.leave.security.AuthenticatedUser;
import com.example.leave.service.LeaveBalanceService;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Endpoints for leave balances. Open to every role; the service limits whose balances a user sees.
 */
@Tag(name = "Leave balances", description = "Days per leave type and year")
@RestController
@RequestMapping("/api/employees")
public class LeaveBalanceController {

    private static final String YEAR = "Year must be between 2000 and 2100";

    private final LeaveBalanceService balanceService;

    /**
     * @param balanceService the balance rules
     */
    public LeaveBalanceController(LeaveBalanceService balanceService) {
        this.balanceService = balanceService;
    }

    /**
     * Shows the logged-in user's own balances.
     *
     * @param year calendar year; the current one if left out
     * @param user the logged-in user
     * @return one balance per leave type
     */
    @Operation(summary = "Your leave balances", description = "Any role. One balance per leave type: total, used, pending and available days.")
    @GetMapping("/me/leave-balances")
    public List<LeaveBalanceResponse> mine(@RequestParam(required = false) @Min(value = 2000, message = YEAR)
                                           @Max(value = 2100, message = YEAR) Integer year,
                                           AuthenticatedUser user) {
        return balanceService.getBalances(user.employeeId(), year, user);
    }

    /**
     * Shows an employee's balances: to an administrator, the employee, or their manager.
     *
     * @param id   employee ID
     * @param year calendar year; the current one if left out
     * @param user the logged-in user
     * @return one balance per leave type
     */
    @Operation(summary = "An employee's leave balances", description = "ADMIN: anyone. MANAGER: themselves and their direct reports. EMPLOYEE: themselves.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "No such employee")
    @GetMapping("/{id}/leave-balances")
    public List<LeaveBalanceResponse> ofEmployee(@PathVariable Long id,
                                                 @RequestParam(required = false) @Min(value = 2000, message = YEAR)
                                                 @Max(value = 2100, message = YEAR) Integer year,
                                                 AuthenticatedUser user) {
        return balanceService.getBalances(id, year, user);
    }
}
