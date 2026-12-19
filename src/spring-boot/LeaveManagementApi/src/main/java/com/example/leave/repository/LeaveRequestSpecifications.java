package com.example.leave.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

import com.example.leave.dto.LeaveRequestFilter;
import com.example.leave.entity.Employee;
import com.example.leave.entity.LeaveRequest;
import com.example.leave.security.AuthenticatedUser;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

/**
 * Builds the WHERE clause for listing leave requests.
 */
public final class LeaveRequestSpecifications {

    private LeaveRequestSpecifications() {
        // static methods only
    }

    /**
     * @param filter the requested restrictions
     * @param user   the logged-in user, who sees only some requests
     * @return a condition combining both
     */
    public static Specification<LeaveRequest> matching(LeaveRequestFilter filter, AuthenticatedUser user) {
        return (request, query, builder) -> {
            Join<LeaveRequest, Employee> employee = request.join("employee");
            List<Predicate> conditions = new ArrayList<>();
            // Part of the query rather than a check afterwards, so page sizes and totals stay correct.
            if (!user.isAdmin()) {
                Join<Employee, Employee> manager = employee.join("manager", JoinType.LEFT);
                conditions.add(builder.or(
                        builder.equal(employee.get("id"), user.employeeId()),
                        builder.equal(manager.get("id"), user.employeeId())));
            }
            if (filter.employeeId() != null) {
                conditions.add(builder.equal(employee.get("id"), filter.employeeId()));
            }
            if (filter.status() != null) {
                conditions.add(builder.equal(request.get("status"), filter.status()));
            }
            if (filter.leaveType() != null) {
                conditions.add(builder.equal(request.get("leaveType"), filter.leaveType()));
            }
            if (filter.from() != null) {
                conditions.add(builder.greaterThanOrEqualTo(request.get("endDate"), filter.from()));
            }
            if (filter.to() != null) {
                conditions.add(builder.lessThanOrEqualTo(request.get("startDate"), filter.to()));
            }
            return builder.and(conditions.toArray(Predicate[]::new));
        };
    }
}
