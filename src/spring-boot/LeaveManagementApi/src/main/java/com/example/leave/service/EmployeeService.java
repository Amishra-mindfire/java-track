package com.example.leave.service;

import org.springframework.data.domain.Pageable;

import com.example.leave.dto.CreateEmployeeRequest;
import com.example.leave.dto.EmployeeFilter;
import com.example.leave.dto.EmployeeRequest;
import com.example.leave.dto.EmployeeResponse;
import com.example.leave.dto.PageResponse;
import com.example.leave.entity.Role;
import com.example.leave.exception.BusinessRuleException;
import com.example.leave.exception.DuplicateResourceException;
import com.example.leave.exception.ForbiddenException;
import com.example.leave.exception.ResourceNotFoundException;
import com.example.leave.security.AuthenticatedUser;

/**
 * Manages the employees of the company.
 * <p>
 * Which role may call a method is checked on the endpoint. The methods that take the logged-in user
 * check what depends on the data: whose details that user may see, and changes they may not make to
 * themselves.
 */
public interface EmployeeService {

    /**
     * Adds a new, active employee together with their login.
     *
     * @param request their details, role and first password
     * @return the saved employee
     * @throws DuplicateResourceException if the email is already in use
     * @throws BusinessRuleException      if the manager does not exist, has left, or has no managing role
     */
    EmployeeResponse create(CreateEmployeeRequest request);

    /**
     * Shows one employee to an administrator, to the employee themselves, or to their manager.
     *
     * @param id   employee ID
     * @param user the logged-in user
     * @return the employee, active or not
     * @throws ResourceNotFoundException if there is none
     * @throws ForbiddenException        if the user may not see this employee
     */
    EmployeeResponse get(Long id, AuthenticatedUser user);

    /**
     * Lists employees: all of them for an administrator, only their direct reports for a manager.
     *
     * @param filter   which employees to include
     * @param pageable page number, page size and order
     * @param user     the logged-in user
     * @return one page of employees
     * @throws ForbiddenException if a manager asks for someone else's reports
     */
    PageResponse<EmployeeResponse> list(EmployeeFilter filter, Pageable pageable, AuthenticatedUser user);

    /**
     * Replaces all details of an employee.
     *
     * @param id      employee ID
     * @param request the new details
     * @return the changed employee
     * @throws ResourceNotFoundException  if there is no such employee
     * @throws DuplicateResourceException if the email belongs to someone else
     * @throws BusinessRuleException      if the manager does not exist, has left, has no managing role, or
     *                                    reports to this employee
     */
    EmployeeResponse update(Long id, EmployeeRequest request);

    /**
     * Gives an employee another role.
     *
     * @param id   employee ID
     * @param role the new role
     * @param user the logged-in administrator
     * @return the changed employee
     * @throws ResourceNotFoundException if there is no such employee
     * @throws BusinessRuleException     if it is the user's own role, or the employee still manages others
     *                                   and would no longer be allowed to
     */
    EmployeeResponse changeRole(Long id, Role role, AuthenticatedUser user);

    /**
     * Marks an employee as having left and cancels their pending leave requests. The row is kept, because
     * leave history refers to it. Doing it again has no effect.
     *
     * @param id   employee ID
     * @param user the logged-in administrator
     * @throws ResourceNotFoundException if there is no such employee
     * @throws BusinessRuleException     if it is the user themselves, or active employees still report to
     *                                   them
     */
    void deactivate(Long id, AuthenticatedUser user);
}
