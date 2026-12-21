package com.example.leave.controller;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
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

import com.example.leave.dto.DecisionRequest;
import com.example.leave.dto.LeaveRequestFilter;
import com.example.leave.dto.LeaveRequestRequest;
import com.example.leave.dto.LeaveRequestResponse;
import com.example.leave.dto.PageResponse;
import com.example.leave.dto.RejectionRequest;
import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;
import com.example.leave.exception.InvalidRequestException;
import com.example.leave.security.AuthenticatedUser;
import com.example.leave.service.LeaveRequestService;
import com.example.leave.validation.SortValidator;

import jakarta.validation.Valid;

/**
 * Endpoints for leave requests and their approval. Every role can apply; approving and rejecting need
 * the MANAGER or ADMIN role. The service decides whose requests a user may see, change or decide on.
 */
@Tag(name = "Leave requests", description = "Applying for leave and the approval workflow")
@RestController
@RequestMapping("/api/leave-requests")
public class LeaveRequestController {

    /** Fields that the list can be sorted by. */
    private static final List<String> SORT_FIELDS = List.of("id", "startDate", "endDate", "leaveType", "status",
            "workingDays", "createdAt");

    private final LeaveRequestService leaveRequestService;

    /**
     * @param leaveRequestService the leave rules
     */
    public LeaveRequestController(LeaveRequestService leaveRequestService) {
        this.leaveRequestService = leaveRequestService;
    }

    /**
     * Applies for leave for the logged-in user.
     *
     * @param request type, dates and reason
     * @param user    the logged-in user
     * @return 201 with the pending request and its address
     */
    @Operation(summary = "Apply for leave", description = "Any role, for themselves. Weekends are not counted; the request must fit the available days.")
    @ApiResponse(responseCode = "201", description = "Created as PENDING")
    @ApiResponse(responseCode = "409", description = "Overlaps another pending or approved request")
    @ApiResponse(responseCode = "422", description = "Starts in the past, spans two years, is only a weekend, or needs more days than are available")
    @PostMapping
    public ResponseEntity<LeaveRequestResponse> apply(@Valid @RequestBody LeaveRequestRequest request,
                                                      AuthenticatedUser user) {
        LeaveRequestResponse created = leaveRequestService.apply(request, user);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").build(created.id());
        return ResponseEntity.created(location).body(created);
    }

    /**
     * Shows one request.
     *
     * @param id   request ID
     * @param user the logged-in user
     * @return the request
     */
    @Operation(summary = "One leave request", description = "ADMIN: any. MANAGER: their own and their direct reports'. EMPLOYEE: their own.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "No such request")
    @GetMapping("/{id}")
    public LeaveRequestResponse get(@PathVariable Long id, AuthenticatedUser user) {
        return leaveRequestService.get(id, user);
    }

    /**
     * Lists requests, for example {@code /api/leave-requests?status=PENDING&from=2027-03-01&sort=startDate}.
     *
     * @param employeeId only this employee's requests
     * @param status     only this status
     * @param leaveType  only this kind of leave
     * @param from       only leave that is not over before this day
     * @param to         only leave that does not start after this day
     * @param pageable   {@code page}, {@code size} and {@code sort}; newest start date first by default
     * @param user       the logged-in user
     * @return one page of requests
     */
    @Operation(summary = "List leave requests", description = "ADMIN: all. MANAGER: their own and their direct reports'. EMPLOYEE: their own. Newest start date first by default.")
    @GetMapping
    public PageResponse<LeaveRequestResponse> list(
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) LeaveStatus status,
            @RequestParam(required = false) LeaveType leaveType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @PageableDefault(size = 20, sort = "startDate", direction = Sort.Direction.DESC) Pageable pageable,
            AuthenticatedUser user) {
        if (from != null && to != null && to.isBefore(from)) {
            throw new InvalidRequestException("'to' cannot be before 'from'.");
        }
        LeaveRequestFilter filter = new LeaveRequestFilter(employeeId, status, leaveType, from, to);
        return leaveRequestService.list(filter, SortValidator.validated(pageable, SORT_FIELDS), user);
    }

    /**
     * Changes the user's own pending request.
     *
     * @param id      request ID
     * @param request the new type, dates and reason
     * @param user    the logged-in user
     * @return the changed request
     */
    @Operation(summary = "Change your pending request", description = "The employee who applied, while it is PENDING. Same checks as applying.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "No such request")
    @ApiResponse(responseCode = "409", description = "No longer pending, or overlaps another request")
    @ApiResponse(responseCode = "422", description = "Breaks a leave rule")
    @PutMapping("/{id}")
    public LeaveRequestResponse update(@PathVariable Long id, @Valid @RequestBody LeaveRequestRequest request,
                                       AuthenticatedUser user) {
        return leaveRequestService.update(id, request, user);
    }

    /**
     * Deletes the user's own pending request.
     *
     * @param id   request ID
     * @param user the logged-in user
     */
    @Operation(summary = "Delete your pending request", description = "The employee who applied, while it is PENDING. Decided requests are kept; cancel approved leave instead.")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "No such request")
    @ApiResponse(responseCode = "409", description = "No longer pending")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, AuthenticatedUser user) {
        leaveRequestService.delete(id, user);
    }

    /**
     * Approves a request. Only for the employee's manager or an administrator.
     *
     * @param id      request ID
     * @param request optional comment; the body may be left out
     * @param user    the logged-in user
     * @return the approved request
     */
    @Operation(summary = "Approve a request", description = "The employee's manager or an ADMIN, never on their own leave. Takes the days from the balance and emails the employee.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "No such request")
    @ApiResponse(responseCode = "409", description = "Already decided")
    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN')")
    public LeaveRequestResponse approve(@PathVariable Long id,
                                        @Valid @RequestBody(required = false) DecisionRequest request,
                                        AuthenticatedUser user) {
        return leaveRequestService.approve(id, request == null ? null : request.comment(), user);
    }

    /**
     * Rejects a request with a reason. Only for the employee's manager or an administrator.
     *
     * @param id      request ID
     * @param request the reason
     * @param user    the logged-in user
     * @return the rejected request
     */
    @Operation(summary = "Reject a request", description = "The employee's manager or an ADMIN, never on their own leave. A reason is required; the employee is emailed.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "No such request")
    @ApiResponse(responseCode = "409", description = "Already decided")
    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN')")
    public LeaveRequestResponse reject(@PathVariable Long id, @Valid @RequestBody RejectionRequest request,
                                       AuthenticatedUser user) {
        return leaveRequestService.reject(id, request.comment(), user);
    }

    /**
     * Cancels the user's own pending request, or approved leave that has not started.
     *
     * @param id   request ID
     * @param user the logged-in user
     * @return the cancelled request
     */
    @Operation(summary = "Cancel your request", description = "The employee who applied: a PENDING request, or APPROVED leave that has not started, which gives its days back.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "404", description = "No such request")
    @ApiResponse(responseCode = "409", description = "Rejected, already cancelled, or the leave has started")
    @PostMapping("/{id}/cancel")
    public LeaveRequestResponse cancel(@PathVariable Long id, AuthenticatedUser user) {
        return leaveRequestService.cancel(id, user);
    }
}
