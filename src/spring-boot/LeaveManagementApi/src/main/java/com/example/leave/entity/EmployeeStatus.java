package com.example.leave.entity;

/**
 * Whether a person currently works for the company.
 */
public enum EmployeeStatus {

    /** Can log in, apply for leave and be someone's manager. */
    ACTIVE,

    /** Has left. The row is kept because leave history refers to it, but they can no longer log in. */
    INACTIVE
}
