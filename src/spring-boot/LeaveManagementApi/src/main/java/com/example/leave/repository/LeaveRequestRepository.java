package com.example.leave.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.leave.entity.LeaveRequest;
import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;

import jakarta.persistence.LockModeType;

/**
 * Reads and writes {@link LeaveRequest} rows.
 */
public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long>,
        JpaSpecificationExecutor<LeaveRequest> {

    /**
     * Finds one page of the requests that match a condition, with the employee and the decider loaded in
     * the same query.
     *
     * @param condition which requests to include
     * @param pageable  page number, page size and order
     * @return the page
     */
    @Override
    @EntityGraph(attributePaths = {"employee", "decidedBy"})
    Page<LeaveRequest> findAll(Specification<LeaveRequest> condition, Pageable pageable);

    /**
     * Finds out whose request it is, so that employee can be locked before the request is read.
     *
     * @param id request ID
     * @return the employee's ID, or empty if there is no such request
     */
    @Query("SELECT r.employee.id FROM LeaveRequest r WHERE r.id = :id")
    Optional<Long> findEmployeeIdById(@Param("id") Long id);

    /**
     * Loads a request and locks its row until the transaction ends. A locking read always returns the
     * latest saved version, even where MySQL would otherwise show the state from the start of the
     * transaction.
     *
     * @param id request ID
     * @return the locked request, or empty if there is none
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM LeaveRequest r WHERE r.id = :id")
    Optional<LeaveRequest> findByIdForUpdate(@Param("id") Long id);

    /**
     * @param employeeId whose requests
     * @param status     which status
     * @return the employee's requests with that status
     */
    List<LeaveRequest> findByEmployeeIdAndStatus(Long employeeId, LeaveStatus status);

    /**
     * Tells whether an employee already has a request covering any day of a period. Two periods
     * overlap exactly when each one starts no later than the other one ends.
     *
     * @param employeeId whose requests
     * @param startDate  first day of the period
     * @param endDate    last day of the period
     * @param statuses   which requests count, normally the pending and approved ones
     * @param excludedId a request to ignore, so that an edited request does not overlap itself; may be null
     * @return whether there is an overlap
     */
    @Query("""
            SELECT COUNT(r) > 0 FROM LeaveRequest r
            WHERE r.employee.id = :employeeId
              AND r.status IN :statuses
              AND r.startDate <= :endDate
              AND r.endDate >= :startDate
              AND (:excludedId IS NULL OR r.id <> :excludedId)
            """)
    boolean existsOverlapping(@Param("employeeId") Long employeeId,
                              @Param("startDate") LocalDate startDate,
                              @Param("endDate") LocalDate endDate,
                              @Param("statuses") Collection<LeaveStatus> statuses,
                              @Param("excludedId") Long excludedId);

    /**
     * Adds up the working days of an employee's requests that start within a period. Used to count the
     * days that pending requests would take from a balance if they were all approved.
     *
     * @param employeeId whose requests
     * @param leaveType  kind of leave
     * @param status     which requests count
     * @param from       first start date to include, e.g. 1 January
     * @param to         last start date to include, e.g. 31 December
     * @param excludedId a request to ignore, for example the one being edited; may be null
     * @return the total, or 0 if there are no such requests
     */
    @Query("""
            SELECT COALESCE(SUM(r.workingDays), 0) FROM LeaveRequest r
            WHERE r.employee.id = :employeeId
              AND r.leaveType = :leaveType
              AND r.status = :status
              AND r.startDate BETWEEN :from AND :to
              AND (:excludedId IS NULL OR r.id <> :excludedId)
            """)
    long sumWorkingDays(@Param("employeeId") Long employeeId,
                        @Param("leaveType") LeaveType leaveType,
                        @Param("status") LeaveStatus status,
                        @Param("from") LocalDate from,
                        @Param("to") LocalDate to,
                        @Param("excludedId") Long excludedId);
}
