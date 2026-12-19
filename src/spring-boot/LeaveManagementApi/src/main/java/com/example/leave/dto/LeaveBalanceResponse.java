package com.example.leave.dto;

import com.example.leave.entity.LeaveType;

/**
 * An employee's days of one leave type in one year.
 *
 * @param leaveType     kind of leave
 * @param year          calendar year
 * @param totalDays     days granted for the year
 * @param usedDays      days taken by approved leave
 * @param pendingDays   days asked for by requests still waiting for a decision
 * @param availableDays days that can still be asked for: total minus used minus pending
 */
public record LeaveBalanceResponse(LeaveType leaveType, int year, int totalDays, int usedDays, int pendingDays,
                                   int availableDays) {
}
