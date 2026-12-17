package com.example.leave.dto;

/**
 * Just enough to show who someone is, used where an employee appears inside another object.
 *
 * @param id   employee ID
 * @param name full name
 */
public record EmployeeSummary(Long id, String name) {
}
