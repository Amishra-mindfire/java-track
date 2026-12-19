package com.example.leave.dto;

import java.time.LocalDate;

import com.example.leave.entity.EmployeeStatus;
import com.example.leave.entity.Role;

/**
 * An employee as returned by the API.
 *
 * @param id          employee ID
 * @param firstName   first name
 * @param lastName    last name
 * @param email       email
 * @param department  department name
 * @param designation job title
 * @param joiningDate first working day
 * @param status      whether they still work for the company
 * @param role        what they may do in the application
 * @param manager     their manager, or null
 */
public record EmployeeResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        String department,
        String designation,
        LocalDate joiningDate,
        EmployeeStatus status,
        Role role,
        EmployeeSummary manager) {
}
