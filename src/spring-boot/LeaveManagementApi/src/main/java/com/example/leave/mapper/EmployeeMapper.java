package com.example.leave.mapper;

import org.springframework.stereotype.Component;

import com.example.leave.dto.EmployeeRequest;
import com.example.leave.dto.EmployeeResponse;
import com.example.leave.dto.EmployeeSummary;
import com.example.leave.entity.Employee;

/**
 * Converts between {@link Employee} and its DTOs.
 */
@Component
public class EmployeeMapper {

    /**
     * @param request validated input
     * @param manager the manager it refers to, or null
     * @return a new employee, not saved yet
     */
    public Employee toEntity(EmployeeRequest request, Employee manager) {
        return new Employee(request.firstName(), request.lastName(), request.email(), request.department(),
                request.designation(), request.joiningDate(), manager);
    }

    /**
     * Copies the input onto an existing employee.
     *
     * @param request  validated input
     * @param manager  the manager it refers to, or null
     * @param employee the employee to change
     */
    public void update(EmployeeRequest request, Employee manager, Employee employee) {
        employee.update(request.firstName(), request.lastName(), request.email(), request.department(),
                request.designation(), request.joiningDate(), manager);
    }

    /**
     * @param employee the employee; its manager is loaded if it is not yet
     * @return what the API returns
     */
    public EmployeeResponse toResponse(Employee employee) {
        return new EmployeeResponse(employee.getId(), employee.getFirstName(), employee.getLastName(),
                employee.getEmail(), employee.getDepartment(), employee.getDesignation(),
                employee.getJoiningDate(), employee.getStatus(), employee.getRole(), toSummary(employee.getManager()));
    }

    /**
     * @param employee an employee, or null
     * @return their ID and name, or null for null
     */
    public EmployeeSummary toSummary(Employee employee) {
        return employee == null ? null : new EmployeeSummary(employee.getId(), employee.getFullName());
    }
}
