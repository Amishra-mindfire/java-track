package com.example.leave.entity;

/**
 * Kind of leave. An employee has a separate yearly balance for each one.
 */
public enum LeaveType {

    /** Short leave for personal matters. */
    CASUAL,

    /** Leave because of illness. */
    SICK,

    /** Planned leave, such as a holiday. */
    EARNED
}
