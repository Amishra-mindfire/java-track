package com.example.leave.service;

import org.springframework.data.domain.Pageable;

import com.example.leave.dto.LeaveRequestFilter;
import com.example.leave.dto.LeaveRequestRequest;
import com.example.leave.dto.LeaveRequestResponse;
import com.example.leave.dto.PageResponse;
import com.example.leave.exception.BusinessRuleException;
import com.example.leave.exception.ConflictException;
import com.example.leave.exception.ForbiddenException;
import com.example.leave.exception.ResourceNotFoundException;
import com.example.leave.security.AuthenticatedUser;

/**
 * Leave requests: applying, viewing, changing and deleting them.
 */
public interface LeaveRequestService {

    /**
     * Applies for leave for the logged-in user.
     *
     * @param request type, dates and reason
     * @param user    the logged-in user
     * @return the new, pending request
     * @throws BusinessRuleException if it starts in the past, spans two years, has no working day, or
     *                               needs more days than are available
     * @throws ConflictException     if it overlaps another pending or approved request
     */
    LeaveRequestResponse apply(LeaveRequestRequest request, AuthenticatedUser user);

    /**
     * @param id   request ID
     * @param user the logged-in user
     * @return the request
     * @throws ResourceNotFoundException if there is none
     * @throws ForbiddenException        unless the user is an administrator, the employee, or their manager
     */
    LeaveRequestResponse get(Long id, AuthenticatedUser user);

    /**
     * Lists requests: all for an administrator, own and the team's for a manager, own for an employee.
     *
     * @param filter   which requests to include
     * @param pageable page number, page size and order
     * @param user     the logged-in user
     * @return one page of requests
     */
    PageResponse<LeaveRequestResponse> list(LeaveRequestFilter filter, Pageable pageable, AuthenticatedUser user);

    /**
     * Changes the user's own pending request, with the same checks as applying.
     *
     * @param id      request ID
     * @param request the new type, dates and reason
     * @param user    the logged-in user
     * @return the changed request
     * @throws ForbiddenException if it is someone else's request
     * @throws ConflictException  if it is no longer pending, or overlaps another request
     */
    LeaveRequestResponse update(Long id, LeaveRequestRequest request, AuthenticatedUser user);

    /**
     * Deletes the user's own pending request. Decided requests are kept as history; approved leave is
     * cancelled instead.
     *
     * @param id   request ID
     * @param user the logged-in user
     * @throws ForbiddenException if it is someone else's request
     * @throws ConflictException  if it is no longer pending
     */
    void delete(Long id, AuthenticatedUser user);
}
