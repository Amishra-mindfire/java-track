package com.example.leave.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.leave.aspect.AuditAction;
import com.example.leave.aspect.Audited;
import com.example.leave.dto.LeaveRequestFilter;
import com.example.leave.dto.LeaveRequestRequest;
import com.example.leave.dto.LeaveRequestResponse;
import com.example.leave.dto.PageResponse;
import com.example.leave.entity.Employee;
import com.example.leave.entity.LeaveRequest;
import com.example.leave.entity.LeaveStatus;
import com.example.leave.event.LeaveDecidedEvent;
import com.example.leave.exception.BusinessRuleException;
import com.example.leave.exception.ConflictException;
import com.example.leave.exception.ForbiddenException;
import com.example.leave.exception.ResourceNotFoundException;
import com.example.leave.mapper.LeaveRequestMapper;
import com.example.leave.repository.EmployeeRepository;
import com.example.leave.repository.LeaveRequestRepository;
import com.example.leave.repository.LeaveRequestSpecifications;
import com.example.leave.security.AuthenticatedUser;
import com.example.leave.util.WorkingDays;

/**
 * Default implementation of {@link LeaveRequestService}.
 * <p>
 * Every method that changes an employee's leave first locks that employee's row. Two requests from the
 * same employee therefore run one after the other, and cannot both pass the overlap and balance checks
 * before either is saved.
 */
@Service
@Transactional(readOnly = true)
public class LeaveRequestServiceImpl implements LeaveRequestService {

    /** Requests that hold days or dates; rejected and cancelled ones do not. */
    static final List<LeaveStatus> ACTIVE_STATUSES = List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

    private static final Logger log = LoggerFactory.getLogger(LeaveRequestServiceImpl.class);

    private final LeaveRequestRepository requestRepository;
    private final EmployeeRepository employeeRepository;
    private final LeaveBalanceService balanceService;
    private final LeaveRequestMapper mapper;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    /**
     * @param requestRepository  leave requests
     * @param employeeRepository employees, for the lock
     * @param balanceService     available days
     * @param mapper             conversion to DTOs
     * @param clock              today's date
     * @param events             announces decisions, for the notifications
     */
    public LeaveRequestServiceImpl(LeaveRequestRepository requestRepository, EmployeeRepository employeeRepository,
                                   LeaveBalanceService balanceService, LeaveRequestMapper mapper, Clock clock,
                                   ApplicationEventPublisher events) {
        this.requestRepository = requestRepository;
        this.employeeRepository = employeeRepository;
        this.balanceService = balanceService;
        this.mapper = mapper;
        this.clock = clock;
        this.events = events;
    }

    @Override
    @Transactional
    @Audited(AuditAction.APPLY_LEAVE)
    public LeaveRequestResponse apply(LeaveRequestRequest request, AuthenticatedUser user) {
        Employee employee = lockEmployee(user.employeeId());
        if (!employee.isActive()) {
            throw new ForbiddenException("Your account is no longer active.");
        }
        int days = checkedWorkingDays(employee, request, null);
        LeaveRequest saved = requestRepository.save(new LeaveRequest(employee, request.leaveType(),
                request.startDate(), request.endDate(), days, request.reason()));
        log.info("Leave request {} created by employee {} for {} days", saved.getId(), employee.getId(), days);
        return mapper.toResponse(saved);
    }

    @Override
    public LeaveRequestResponse get(Long id, AuthenticatedUser user) {
        LeaveRequest request = findRequest(id);
        if (!AccessRules.canView(user, request.getEmployee())) {
            throw new ForbiddenException("You can see only your own leave and that of your team.");
        }
        return mapper.toResponse(request);
    }

    @Override
    public PageResponse<LeaveRequestResponse> list(LeaveRequestFilter filter, Pageable pageable,
                                                   AuthenticatedUser user) {
        return PageResponse.of(requestRepository.findAll(LeaveRequestSpecifications.matching(filter, user), pageable)
                .map(mapper::toResponse));
    }

    @Override
    @Transactional
    @Audited(AuditAction.UPDATE_LEAVE)
    public LeaveRequestResponse update(Long id, LeaveRequestRequest request, AuthenticatedUser user) {
        LeaveRequest leave = findOwnPendingRequest(id, user, "changed");
        int days = checkedWorkingDays(leave.getEmployee(), request, id);
        leave.update(request.leaveType(), request.startDate(), request.endDate(), days, request.reason());
        log.info("Leave request {} changed", id);
        return mapper.toResponse(leave);
    }

    @Override
    @Transactional
    @Audited(AuditAction.DELETE_LEAVE)
    public void delete(Long id, AuthenticatedUser user) {
        LeaveRequest leave = findOwnPendingRequest(id, user, "deleted");
        requestRepository.delete(leave);
        log.info("Leave request {} deleted", id);
    }

    @Override
    @Transactional
    @Audited(AuditAction.APPROVE_LEAVE)
    public LeaveRequestResponse approve(Long id, String comment, AuthenticatedUser user) {
        LeaveRequest leave = findPendingRequestToDecide(id, user);
        // Both changes are in this transaction: if taking the days fails, the request stays pending.
        balanceService.deduct(leave.getEmployee(), leave.getLeaveType(), leave.getStartDate().getYear(),
                leave.getWorkingDays());
        leave.approve(employeeRepository.getReferenceById(user.employeeId()), comment, LocalDateTime.now(clock));
        events.publishEvent(LeaveDecidedEvent.of(leave));
        log.info("Leave request {} approved by employee {}", id, user.employeeId());
        return mapper.toResponse(leave);
    }

    @Override
    @Transactional
    @Audited(AuditAction.REJECT_LEAVE)
    public LeaveRequestResponse reject(Long id, String comment, AuthenticatedUser user) {
        LeaveRequest leave = findPendingRequestToDecide(id, user);
        leave.reject(employeeRepository.getReferenceById(user.employeeId()), comment, LocalDateTime.now(clock));
        events.publishEvent(LeaveDecidedEvent.of(leave));
        log.info("Leave request {} rejected by employee {}", id, user.employeeId());
        return mapper.toResponse(leave);
    }

    @Override
    @Transactional
    @Audited(AuditAction.CANCEL_LEAVE)
    public LeaveRequestResponse cancel(Long id, AuthenticatedUser user) {
        LeaveRequest leave = lockRequest(id);
        if (!AccessRules.isSelf(user, leave.getEmployee())) {
            throw new ForbiddenException("Only the employee who applied can cancel a request.");
        }
        if (leave.getStatus() == LeaveStatus.APPROVED) {
            if (!leave.getStartDate().isAfter(LocalDate.now(clock))) {
                throw new ConflictException("Leave that has already started cannot be cancelled.");
            }
            balanceService.restore(leave.getEmployee(), leave.getLeaveType(), leave.getStartDate().getYear(),
                    leave.getWorkingDays());
        } else if (!leave.isPending()) {
            throw new ConflictException("This request is " + leave.getStatus() + " and cannot be cancelled.");
        }
        leave.cancel();
        log.info("Leave request {} cancelled", id);
        return mapper.toResponse(leave);
    }

    /**
     * Checks everything that applying and changing have in common.
     *
     * @param employee   whose leave; already locked
     * @param request    the requested leave
     * @param excludedId the request being changed, so it does not clash with itself; null when applying
     * @return the number of working days
     */
    private int checkedWorkingDays(Employee employee, LeaveRequestRequest request, Long excludedId) {
        LocalDate today = LocalDate.now(clock);
        if (request.startDate().isBefore(today)) {
            throw new BusinessRuleException("Leave cannot start in the past.");
        }
        if (request.startDate().getYear() != request.endDate().getYear()) {
            // Each year has its own balance, so one request may only use one of them.
            throw new BusinessRuleException("Leave cannot span two years. Apply for each year separately.");
        }
        int days = WorkingDays.between(request.startDate(), request.endDate());
        if (days == 0) {
            throw new BusinessRuleException("The leave covers only a weekend, so no days would be taken.");
        }
        if (requestRepository.existsOverlapping(employee.getId(), request.startDate(), request.endDate(),
                ACTIVE_STATUSES, excludedId)) {
            throw new ConflictException("The leave overlaps another pending or approved request.");
        }
        int available = balanceService.availableDays(employee, request.leaveType(),
                request.startDate().getYear(), excludedId);
        if (days > available) {
            throw new BusinessRuleException("Not enough " + request.leaveType() + " leave: " + available
                    + " days available, " + days + " requested.");
        }
        return days;
    }

    /** Loads a request that belongs to the user and is pending, holding the locks. */
    private LeaveRequest findOwnPendingRequest(Long id, AuthenticatedUser user, String action) {
        LeaveRequest leave = lockRequest(id);
        if (!AccessRules.isSelf(user, leave.getEmployee())) {
            throw new ForbiddenException("Only the employee who applied can change or delete a request.");
        }
        if (!leave.isPending()) {
            throw new ConflictException("Only a pending request can be " + action + ". This one is "
                    + leave.getStatus() + ".");
        }
        return leave;
    }

    /** Loads a pending request that the user may decide on, holding the locks. */
    private LeaveRequest findPendingRequestToDecide(Long id, AuthenticatedUser user) {
        LeaveRequest leave = lockRequest(id);
        if (!AccessRules.canDecide(user, leave.getEmployee())) {
            throw new ForbiddenException("Only the employee's manager or an administrator can decide, "
                    + "and never on their own leave.");
        }
        if (!leave.isPending()) {
            throw new ConflictException("This request has already been decided: it is " + leave.getStatus() + ".");
        }
        return leave;
    }

    /**
     * Locks the employee first, as every other change does, so locks are always taken in the same order
     * and two transactions cannot wait for each other forever. The request is then read with a lock too,
     * which returns its latest saved state.
     */
    private LeaveRequest lockRequest(Long id) {
        Long employeeId = requestRepository.findEmployeeIdById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request", id));
        lockEmployee(employeeId);
        return requestRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request", id));
    }

    private LeaveRequest findRequest(Long id) {
        return requestRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Leave request", id));
    }

    /** Waits until no other transaction changes this employee's leave, and keeps others waiting until commit. */
    private Employee lockEmployee(Long employeeId) {
        return employeeRepository.findByIdForUpdate(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
    }
}
