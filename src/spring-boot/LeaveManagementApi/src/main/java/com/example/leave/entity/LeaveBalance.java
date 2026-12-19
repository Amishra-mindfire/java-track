package com.example.leave.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * How many days of one leave type an employee has in one year, and how many of them are used.
 */
@Entity
@Table(name = "leave_balances",
        uniqueConstraints = @UniqueConstraint(columnNames = {"employee_id", "leave_type", "leave_year"}))
public class LeaveBalance extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveType leaveType;

    /** Not called {@code year}, which is a reserved word in some databases. */
    @Column(nullable = false)
    private int leaveYear;

    @Column(nullable = false)
    private int totalDays;

    @Column(nullable = false)
    private int usedDays;

    /** For JPA. */
    protected LeaveBalance() {
    }

    /**
     * Creates an unused balance.
     *
     * @param employee  whose balance it is
     * @param leaveType kind of leave
     * @param leaveYear calendar year, e.g. 2026
     * @param totalDays days granted for that year
     */
    public LeaveBalance(Employee employee, LeaveType leaveType, int leaveYear, int totalDays) {
        this.employee = employee;
        this.leaveType = leaveType;
        this.leaveYear = leaveYear;
        this.totalDays = totalDays;
        this.usedDays = 0;
    }

    /**
     * @return whose balance it is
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
     * @return calendar year
     */
    public int getLeaveYear() {
        return leaveYear;
    }

    /**
     * @return days granted for the year
     */
    public int getTotalDays() {
        return totalDays;
    }

    /**
     * @return days taken by approved requests
     */
    public int getUsedDays() {
        return usedDays;
    }

    /**
     * Takes days when leave is approved.
     *
     * @param days days to take
     * @throws IllegalStateException if fewer days remain; the service checks this first, so it means a bug
     */
    public void deduct(int days) {
        if (days > getRemainingDays()) {
            throw new IllegalStateException("Balance " + getId() + " has only " + getRemainingDays() + " days left");
        }
        usedDays += days;
    }

    /**
     * Gives days back when approved leave is cancelled.
     *
     * @param days days to give back
     * @throws IllegalStateException if more days would be given back than were used
     */
    public void restore(int days) {
        if (days > usedDays) {
            throw new IllegalStateException("Balance " + getId() + " has only " + usedDays + " used days");
        }
        usedDays -= days;
    }

    /**
     * Calculated rather than stored, so it can never disagree with the other two numbers.
     *
     * @return days still unused
     */
    public int getRemainingDays() {
        return totalDays - usedDays;
    }
}
