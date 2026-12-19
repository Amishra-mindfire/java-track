package com.example.leave.service;

import org.springframework.data.domain.Pageable;

import com.example.leave.dto.CreateEmployeeRequest;
import com.example.leave.dto.EmployeeFilter;
import com.example.leave.dto.EmployeeRequest;
import com.example.leave.dto.EmployeeResponse;
import com.example.leave.dto.PageResponse;
import com.example.leave.exception.BusinessRuleException;
import com.example.leave.exception.DuplicateResourceException;
import com.example.leave.exception.ResourceNotFoundException;

/**
 * Manages the employees of the company.
 */
public interface EmployeeService {

    /**
     * Adds a new, active employee together with their login.
     *
     * @param request their details, role and first password
     * @return the saved employee
     * @throws DuplicateResourceException if the email is already in use
     * @throws BusinessRuleException      if the manager does not exist or has left
     */
    EmployeeResponse create(CreateEmployeeRequest request);

    /**
     * @param id employee ID
     * @return the employee, active or not
     * @throws ResourceNotFoundException if there is none
     */
    EmployeeResponse get(Long id);

    /**
     * @param filter   which employees to include
     * @param pageable page number, page size and order
     * @return one page of employees
     */
    PageResponse<EmployeeResponse> list(EmployeeFilter filter, Pageable pageable);

    /**
     * Replaces all details of an employee.
     *
     * @param id      employee ID
     * @param request the new details
     * @return the changed employee
     * @throws ResourceNotFoundException  if there is no such employee
     * @throws DuplicateResourceException if the email belongs to someone else
     * @throws BusinessRuleException      if the manager does not exist, has left, or reports to this
     *                                    employee
     */
    EmployeeResponse update(Long id, EmployeeRequest request);

    /**
     * Marks an employee as having left. The row is kept, because leave history refers to it. Doing it
     * again has no effect.
     *
     * @param id employee ID
     * @throws ResourceNotFoundException if there is no such employee
     * @throws BusinessRuleException     if active employees still report to them
     */
    void deactivate(Long id);
}
