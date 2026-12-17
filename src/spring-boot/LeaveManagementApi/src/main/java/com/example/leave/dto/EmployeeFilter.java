package com.example.leave.dto;

import com.example.leave.entity.EmployeeStatus;

/**
 * Which employees to list. A null field does not restrict the result; several are combined with AND.
 *
 * @param department exact department name
 * @param status     employment status
 * @param managerId  only direct reports of this manager
 * @param search     text contained in the full name or the email
 */
public record EmployeeFilter(String department, EmployeeStatus status, Long managerId, String search) {
}
