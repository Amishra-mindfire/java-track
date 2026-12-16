package com.example.leave.entity;

/**
 * What a user is allowed to do. Each user has exactly one role.
 */
public enum Role {

    /** Works with their own profile, balances and leave requests. */
    EMPLOYEE,

    /** Can also see their direct reports and decide on their leave requests. */
    MANAGER,

    /** Manages all employees and can decide on anyone's leave request except their own. */
    ADMIN
}
