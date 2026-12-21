package com.example.leave.controller;

import java.net.URI;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.example.leave.dto.ChangeRoleRequest;
import com.example.leave.dto.CreateEmployeeRequest;
import com.example.leave.dto.EmployeeFilter;
import com.example.leave.dto.EmployeeRequest;
import com.example.leave.dto.EmployeeResponse;
import com.example.leave.dto.PageResponse;
import com.example.leave.entity.EmployeeStatus;
import com.example.leave.security.AuthenticatedUser;
import com.example.leave.service.EmployeeService;
import com.example.leave.validation.InputNormalizer;
import com.example.leave.validation.SortValidator;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/**
 * Endpoints for managing employees.
 * <p>
 * {@code @PreAuthorize} states which roles may call each endpoint; others get 403 before the method runs.
 * Whose data a manager or employee may see is checked by the service.
 */
@Tag(name = "Employees", description = "Employees, their managers and roles")
@RestController
@RequestMapping("/api/employees")
public class EmployeeController {

    /** Fields that the list can be sorted by. */
    private static final List<String> SORT_FIELDS = List.of("id", "firstName", "lastName", "email", "department",
            "designation", "joiningDate", "status");

    private final EmployeeService employeeService;

    /**
     * @param employeeService the business rules
     */
    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    /**
     * Adds an employee and their login.
     *
     * @param request their details, role and first password
     * @return 201 with the employee, and their address in the {@code Location} header
     */
    @Operation(summary = "Add an employee with their login", description = "ADMIN only. The employee starts ACTIVE; their manager must have the MANAGER or ADMIN role.")
    @ApiResponse(responseCode = "201", description = "Created; the Location header has its address")
    @ApiResponse(responseCode = "409", description = "The email is already in use")
    @ApiResponse(responseCode = "422", description = "The manager does not exist, has left, or cannot manage")
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EmployeeResponse> create(@Valid @RequestBody CreateEmployeeRequest request) {
        EmployeeResponse created = employeeService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").build(created.id());
        return ResponseEntity.created(location).body(created);
    }

    /**
     * Shows the logged-in user's own details.
     *
     * @param user the logged-in user
     * @return their details
     */
    @Operation(summary = "Your own details", description = "Any role.")
    @GetMapping("/me")
    public EmployeeResponse me(AuthenticatedUser user) {
        return employeeService.get(user.employeeId(), user);
    }

    /**
     * Shows one employee: to an administrator, to the employee themselves, or to their manager.
     *
     * @param id   employee ID
     * @param user the logged-in user
     * @return the employee
     */
    @Operation(summary = "One employee", description = "ADMIN: anyone. MANAGER: themselves and their direct reports. EMPLOYEE: themselves.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "No such employee")
    @GetMapping("/{id}")
    public EmployeeResponse get(@PathVariable Long id, AuthenticatedUser user) {
        return employeeService.get(id, user);
    }

    /**
     * Lists employees: all of them for an administrator, the direct reports for a manager. For example
     * {@code /api/employees?department=Engineering&status=ACTIVE&sort=joiningDate,desc&page=0&size=10}.
     *
     * @param department only this department
     * @param status     only this employment status
     * @param managerId  only direct reports of this manager
     * @param search     only employees whose full name or email contains this text
     * @param pageable   {@code page} (from 0), {@code size} (at most 100) and {@code sort}
     * @param user       the logged-in user
     * @return one page of employees
     */
    @Operation(summary = "List employees", description = "ADMIN: everyone. MANAGER: only their direct reports. Filters are combined; sort by id, firstName, lastName, email, department, designation, joiningDate or status.")
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public PageResponse<EmployeeResponse> list(
            @RequestParam(required = false) String department,
            @RequestParam(required = false) EmployeeStatus status,
            @RequestParam(required = false) Long managerId,
            @RequestParam(required = false)
            @Size(max = 100, message = "Search text can have at most 100 characters") String search,
            @PageableDefault(size = 20, sort = {"lastName", "firstName"}) Pageable pageable,
            AuthenticatedUser user) {
        EmployeeFilter filter = new EmployeeFilter(InputNormalizer.text(department), status, managerId,
                InputNormalizer.text(search));
        return employeeService.list(filter, SortValidator.validated(pageable, SORT_FIELDS), user);
    }

    /**
     * Replaces all details of an employee.
     *
     * @param id      employee ID
     * @param request the complete new details
     * @return the changed employee
     */
    @Operation(summary = "Replace an employee's details", description = "ADMIN only. All fields are required; the role and status change through their own endpoints.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "No such employee")
    @ApiResponse(responseCode = "409", description = "The email belongs to someone else")
    @ApiResponse(responseCode = "422", description = "The manager is not allowed, or reports to this employee")
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public EmployeeResponse update(@PathVariable Long id, @Valid @RequestBody EmployeeRequest request) {
        return employeeService.update(id, request);
    }

    /**
     * Gives an employee another role.
     *
     * @param id      employee ID
     * @param request the new role
     * @param user    the logged-in administrator
     * @return the changed employee
     */
    @Operation(summary = "Give an employee another role", description = "ADMIN only. Not your own role; not EMPLOYEE while they still manage others.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "No such employee")
    @ApiResponse(responseCode = "422", description = "Not allowed for this employee")
    @PutMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public EmployeeResponse changeRole(@PathVariable Long id, @Valid @RequestBody ChangeRoleRequest request,
                                       AuthenticatedUser user) {
        return employeeService.changeRole(id, request.role(), user);
    }

    /**
     * Marks an employee as having left. Their data is kept for the leave history.
     *
     * @param id   employee ID
     * @param user the logged-in administrator
     */
    @Operation(summary = "Mark an employee as having left", description = "ADMIN only. Their data is kept and their pending leave is cancelled. Calling it again changes nothing.")
    @ApiResponse(responseCode = "204", description = "Deactivated")
    @ApiResponse(responseCode = "404", description = "No such employee")
    @ApiResponse(responseCode = "422", description = "It is you, or active employees still report to them")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable Long id, AuthenticatedUser user) {
        employeeService.deactivate(id, user);
    }
}
