package com.example.leave.entity;

/**
 * Where a leave request is in its workflow. A request starts as {@link #PENDING}; an approved one
 * can still be cancelled, while {@link #REJECTED} and {@link #CANCELLED} are final.
 */
public enum LeaveStatus {

    /** Waiting for a decision. Only in this state can the request be edited or deleted. */
    PENDING,

    /** Accepted; its days have been deducted from the balance. */
    APPROVED,

    /** Refused; the balance is unchanged. */
    REJECTED,

    /** Withdrawn by the employee; days that had been deducted are given back. */
    CANCELLED
}
