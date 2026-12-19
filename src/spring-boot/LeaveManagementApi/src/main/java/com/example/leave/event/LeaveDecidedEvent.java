package com.example.leave.event;

import java.time.LocalDate;

import com.example.leave.entity.Employee;
import com.example.leave.entity.LeaveRequest;
import com.example.leave.entity.LeaveStatus;
import com.example.leave.entity.LeaveType;

/**
 * A leave request was approved or rejected.
 * <p>
 * It carries copies of the values instead of the entity, because it is handled on another thread after
 * the transaction has ended, when an entity can no longer load its related data.
 *
 * @param requestId     the request
 * @param employeeEmail where to send the notification
 * @param employeeName  the employee's first name, for the greeting
 * @param leaveType     kind of leave
 * @param startDate     first day away
 * @param endDate       last day away
 * @param workingDays   days taken from the balance
 * @param status        APPROVED or REJECTED
 * @param decidedBy     full name of the manager or administrator
 * @param comment       their comment, or null
 */
public record LeaveDecidedEvent(Long requestId, String employeeEmail, String employeeName, LeaveType leaveType,
                                LocalDate startDate, LocalDate endDate, int workingDays, LeaveStatus status,
                                String decidedBy, String comment) {

    /**
     * @param request a request that has just been decided; the transaction must still be open
     * @return the event describing the decision
     */
    public static LeaveDecidedEvent of(LeaveRequest request) {
        Employee employee = request.getEmployee();
        return new LeaveDecidedEvent(request.getId(), employee.getEmail(), employee.getFirstName(),
                request.getLeaveType(), request.getStartDate(), request.getEndDate(), request.getWorkingDays(),
                request.getStatus(), request.getDecidedBy().getFullName(), request.getDecisionComment());
    }

    /** Leaves out the email address, name and comment, so printing the event reveals no personal data. */
    @Override
    public String toString() {
        return "LeaveDecidedEvent[requestId=" + requestId + ", status=" + status + "]";
    }
}
