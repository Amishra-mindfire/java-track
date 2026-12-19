package com.example.leave.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * An employee's request to be away from {@code startDate} to {@code endDate}, both included, and
 * the decision made about it.
 */
@Entity
@Table(name = "leave_requests")
public class LeaveRequest extends BaseEntity {

    /** Who wants to be away. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveType leaveType;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate endDate;

    /**
     * Days without weekends, counted when the request is made. It is stored so that cancelling gives
     * back exactly what was deducted, even if the way of counting changes in between.
     */
    @Column(nullable = false)
    private int workingDays;

    @Column(nullable = false, length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveStatus status;

    /** The manager or admin who approved or rejected the request; null while undecided. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by_id")
    private Employee decidedBy;

    private LocalDateTime decidedAt;

    @Column(length = 500)
    private String decisionComment;

    /** For JPA. */
    protected LeaveRequest() {
    }

    /**
     * Creates a new request, waiting for a decision.
     *
     * @param employee    who wants to be away
     * @param leaveType   kind of leave
     * @param startDate   first day away
     * @param endDate     last day away
     * @param workingDays number of days in that period without weekends
     * @param reason      why, for the person who decides
     */
    public LeaveRequest(Employee employee, LeaveType leaveType, LocalDate startDate, LocalDate endDate,
                        int workingDays, String reason) {
        this.employee = employee;
        this.leaveType = leaveType;
        this.startDate = startDate;
        this.endDate = endDate;
        this.workingDays = workingDays;
        this.reason = reason;
        this.status = LeaveStatus.PENDING;
    }

    /**
     * Replaces the details of a pending request.
     *
     * @param leaveType   kind of leave
     * @param startDate   first day away
     * @param endDate     last day away
     * @param workingDays number of days without weekends
     * @param reason      why
     */
    public void update(LeaveType leaveType, LocalDate startDate, LocalDate endDate, int workingDays, String reason) {
        requirePending();
        this.leaveType = leaveType;
        this.startDate = startDate;
        this.endDate = endDate;
        this.workingDays = workingDays;
        this.reason = reason;
    }

    /**
     * Records an approval.
     *
     * @param decider the manager or administrator
     * @param comment their note, or null
     * @param at      when
     */
    public void approve(Employee decider, String comment, LocalDateTime at) {
        decide(LeaveStatus.APPROVED, decider, comment, at);
    }

    /**
     * Records a rejection.
     *
     * @param decider the manager or administrator
     * @param comment why
     * @param at      when
     */
    public void reject(Employee decider, String comment, LocalDateTime at) {
        decide(LeaveStatus.REJECTED, decider, comment, at);
    }

    /**
     * Withdraws a pending or approved request. Who decided it, if anyone, is kept.
     */
    public void cancel() {
        if (status != LeaveStatus.PENDING && status != LeaveStatus.APPROVED) {
            throw new IllegalStateException("Leave request " + getId() + " is " + status + " and cannot be cancelled");
        }
        status = LeaveStatus.CANCELLED;
    }

    private void decide(LeaveStatus decision, Employee decider, String comment, LocalDateTime at) {
        requirePending();
        this.status = decision;
        this.decidedBy = decider;
        this.decisionComment = comment;
        this.decidedAt = at;
    }

    /**
     * @return whether the request is still waiting for a decision
     */
    public boolean isPending() {
        return status == LeaveStatus.PENDING;
    }

    /** The service checks the status first, so failing here means a bug. */
    private void requirePending() {
        if (!isPending()) {
            throw new IllegalStateException("Leave request " + getId() + " is " + status + ", not PENDING");
        }
    }

    /**
     * @return who wants to be away
     */
    public Employee getEmployee() {
        return employee;
    }

    /**
     * @return kind of leave
     */
    public LeaveType getLeaveType() {
        return leaveType;
    }

    /**
     * @return first day away
     */
    public LocalDate getStartDate() {
        return startDate;
    }

    /**
     * @return last day away
     */
    public LocalDate getEndDate() {
        return endDate;
    }

    /**
     * @return number of days without weekends
     */
    public int getWorkingDays() {
        return workingDays;
    }

    /**
     * @return why the employee wants to be away
     */
    public String getReason() {
        return reason;
    }

    /**
     * @return where the request is in its workflow
     */
    public LeaveStatus getStatus() {
        return status;
    }

    /**
     * @return who approved or rejected the request, or null
     */
    public Employee getDecidedBy() {
        return decidedBy;
    }

    /**
     * @return when it was approved or rejected, or null
     */
    public LocalDateTime getDecidedAt() {
        return decidedAt;
    }

    /**
     * @return the decider's comment, or null
     */
    public String getDecisionComment() {
        return decisionComment;
    }
}
