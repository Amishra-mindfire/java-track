package com.example.leave.dto;

import java.time.LocalDate;

import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;

/**
 * Which leave requests to list. A null field does not restrict the result.
 *
 * @param employeeId only this employee's requests
 * @param status     only this status
 * @param leaveType  only this kind of leave
 * @param from       only leave that is not over before this day
 * @param to         only leave that does not start after this day
 */
public record LeaveRequestFilter(Long employeeId, LeaveStatus status, LeaveType leaveType, LocalDate from,
                                 LocalDate to) {
}
