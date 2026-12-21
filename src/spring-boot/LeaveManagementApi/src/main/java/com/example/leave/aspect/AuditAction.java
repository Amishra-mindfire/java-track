package com.example.leave.aspect;

/**
 * The actions written to the audit log. One fixed list, so the log can be searched reliably.
 */
public enum AuditAction {

    /** An administrator added an employee and their login. */
    CREATE_EMPLOYEE,

    /** An administrator changed an employee's details. */
    UPDATE_EMPLOYEE,

    /** An administrator gave an employee another role. */
    CHANGE_ROLE,

    /** An administrator marked an employee as having left. */
    DEACTIVATE_EMPLOYEE,

    /** A user changed their own password. */
    CHANGE_PASSWORD,

    /** An employee applied for leave. */
    APPLY_LEAVE,

    /** An employee changed a pending request. */
    UPDATE_LEAVE,

    /** An employee deleted a pending request. */
    DELETE_LEAVE,

    /** A manager or administrator approved a request. */
    APPROVE_LEAVE,

    /** A manager or administrator rejected a request. */
    REJECT_LEAVE,

    /** An employee cancelled a request. */
    CANCEL_LEAVE
}
