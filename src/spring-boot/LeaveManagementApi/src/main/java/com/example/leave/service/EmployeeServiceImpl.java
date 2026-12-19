package com.example.leave.service;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave.dto.CreateEmployeeRequest;
import com.example.leave.dto.EmployeeFilter;
import com.example.leave.dto.EmployeeRequest;
import com.example.leave.dto.EmployeeResponse;
import com.example.leave.dto.PageResponse;
import com.example.leave.entity.Employee;
import com.example.leave.entity.EmployeeStatus;
import com.example.leave.entity.UserAccount;
import com.example.leave.exception.BusinessRuleException;
import com.example.leave.exception.DuplicateResourceException;
import com.example.leave.exception.ResourceNotFoundException;
import com.example.leave.mapper.EmployeeMapper;
import com.example.leave.repository.EmployeeRepository;
import com.example.leave.repository.EmployeeSpecifications;
import com.example.leave.repository.UserAccountRepository;

/**
 * Default implementation of {@link EmployeeService}.
 * <p>
 * Transactions are read-only unless a method says otherwise, which saves Hibernate from looking for
 * changes after a read. In the methods that write, either everything is saved or nothing.
 */
@Service
@Transactional(readOnly = true)
public class EmployeeServiceImpl implements EmployeeService {

    private static final Logger log = LoggerFactory.getLogger(EmployeeServiceImpl.class);

    private final EmployeeRepository employeeRepository;
    private final UserAccountRepository userAccountRepository;
    private final EmployeeMapper employeeMapper;
    private final PasswordEncoder passwordEncoder;

    /**
     * @param employeeRepository    employees
     * @param userAccountRepository logins
     * @param employeeMapper        conversion to and from DTOs
     * @param passwordEncoder       hashes the first password
     */
    public EmployeeServiceImpl(EmployeeRepository employeeRepository, UserAccountRepository userAccountRepository,
                               EmployeeMapper employeeMapper, PasswordEncoder passwordEncoder) {
        this.employeeRepository = employeeRepository;
        this.userAccountRepository = userAccountRepository;
        this.employeeMapper = employeeMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public EmployeeResponse create(CreateEmployeeRequest request) {
        EmployeeRequest details = request.employee();
        requireUnusedEmail(details.email());
        Employee manager = findManager(details.managerId());
        Employee employee = employeeMapper.toEntity(details, manager);
        employee.changeRole(request.role());
        employee = employeeRepository.save(employee);
        // In the same transaction: if this fails, the employee is not saved either.
        userAccountRepository.save(new UserAccount(employee, passwordEncoder.encode(request.password())));
        log.info("Employee {} created with role {}", employee.getId(), employee.getRole());
        return employeeMapper.toResponse(employee);
    }

    @Override
    public EmployeeResponse get(Long id) {
        return employeeMapper.toResponse(findEmployee(id));
    }

    @Override
    public PageResponse<EmployeeResponse> list(EmployeeFilter filter, Pageable pageable) {
        return PageResponse.of(employeeRepository.findAll(EmployeeSpecifications.matching(filter), pageable)
                .map(employeeMapper::toResponse));
    }

    @Override
    @Transactional
    public EmployeeResponse update(Long id, EmployeeRequest request) {
        Employee employee = findEmployee(id);
        if (!employee.getEmail().equals(request.email())) {
            requireUnusedEmail(request.email());
        }
        Employee manager = findManager(employee, request.managerId());
        // No save() needed: Hibernate writes changes to a loaded entity when the transaction commits.
        employeeMapper.update(request, manager, employee);
        log.info("Employee {} updated", id);
        return employeeMapper.toResponse(employee);
    }

    @Override
    @Transactional
    public void deactivate(Long id) {
        // Locked like in findManager(), so nobody can be assigned to this manager at the same moment.
        Employee employee = employeeRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", id));
        if (!employee.isActive()) {
            return;
        }
        if (employeeRepository.existsByManagerIdAndStatus(id, EmployeeStatus.ACTIVE)) {
            throw new BusinessRuleException(
                    "This employee still manages others. Assign them to a different manager first.");
        }
        employee.deactivate();
        log.info("Employee {} deactivated", id);
    }

    private Employee findEmployee(Long id) {
        return employeeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Employee", id));
    }

    private void requireUnusedEmail(String email) {
        if (employeeRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("This email is already in use.");
        }
    }

    /** Finds the manager for a changed employee. An unchanged manager is not checked again. */
    private Employee findManager(Employee employee, Long managerId) {
        Employee current = employee.getManager();
        if (current != null && Objects.equals(current.getId(), managerId)) {
            return current;
        }
        Employee manager = findManager(managerId);
        requireNotBelow(manager, employee);
        return manager;
    }

    /** Finds a manager and locks the row, so that they cannot be deactivated at the same moment. */
    private Employee findManager(Long managerId) {
        if (managerId == null) {
            return null;
        }
        // 422 and not 404: the address of the request is right, a value inside it is not.
        Employee manager = employeeRepository.findByIdForUpdate(managerId)
                .orElseThrow(() -> new BusinessRuleException("Manager " + managerId + " does not exist."));
        if (!manager.isActive()) {
            throw new BusinessRuleException("Manager " + managerId + " no longer works for the company.");
        }
        return manager;
    }

    /**
     * Refuses a manager who is the employee or reports to them, directly or through others. Otherwise
     * two people could approve each other's leave. Remembering who was visited ends the loop even if
     * the data already contained a circle.
     */
    private static void requireNotBelow(Employee manager, Employee employee) {
        Set<Long> visited = new HashSet<>();
        for (Employee next = manager; next != null && visited.add(next.getId()); next = next.getManager()) {
            if (next.getId().equals(employee.getId())) {
                throw new BusinessRuleException(
                        "An employee cannot report to themselves or to someone who reports to them.");
            }
        }
    }
}
