package com.example.leave.dto;

import com.example.leave.entity.Role;
import com.example.leave.validation.ValidPassword;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Sent to add an employee together with their login:
 * <pre>
 * { "employee": { "firstName": "Asha", ... }, "role": "EMPLOYEE", "password": "Welcome@2027" }
 * </pre>
 * The details are nested rather than repeated here, so their rules exist once, in {@link EmployeeRequest}.
 *
 * @param employee the employee's details
 * @param role     what they may do
 * @param password their first password; they can change it after logging in
 */
public record CreateEmployeeRequest(
        @NotNull(message = "Employee details are required") @Valid EmployeeRequest employee,
        @NotNull(message = "Role is required") Role role,
        @NotBlank(message = "Password is required") @ValidPassword String password) {

    /** Keeps the password out of logs and error messages that print this object. */
    @Override
    public String toString() {
        return "CreateEmployeeRequest[employee=" + employee + ", role=" + role + ", password=****]";
    }
}
