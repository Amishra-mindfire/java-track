package com.example.leave.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;

/**
 * A leave request as returned by the API.
 *
 * @param id              request ID
 * @param employee        who asked for the leave
 * @param leaveType       kind of leave
 * @param startDate       first day away
 * @param endDate         last day away
 * @param workingDays     days taken from the balance, without weekends
 * @param reason          why
 * @param status          where the request is in its workflow
 * @param decidedBy       who approved or rejected it, or null
 * @param decidedAt       when, or null
 * @param decisionComment the decider's comment, or null
 * @param createdAt       when the employee applied
 */
public record LeaveRequestResponse(
        Long id,
        EmployeeSummary employee,
        LeaveType leaveType,
        LocalDate startDate,
        LocalDate endDate,
        int workingDays,
        String reason,
        LeaveStatus status,
        EmployeeSummary decidedBy,
        LocalDateTime decidedAt,
        String decisionComment,
        LocalDateTime createdAt) {
}
