package com.example.leave.service;

import com.example.leave.entity.Employee;
import com.example.leave.security.AuthenticatedUser;

/**
 * Who may see and decide on whose data. Kept in one place, so the employee, balance and leave services
 * apply exactly the same rules.
 */
final class AccessRules {

    private AccessRules() {
        // static methods only
    }

    /**
     * @param user     the logged-in user
     * @param employee whose data it is
     * @return whether the user is an administrator, the employee, or the employee's manager
     */
    static boolean canView(AuthenticatedUser user, Employee employee) {
        return user.isAdmin() || isSelf(user, employee) || isManagerOf(user, employee);
    }

    /**
     * Decides who may approve or reject an employee's leave: their manager or an administrator, but
     * never the employee themselves, not even an administrator.
     *
     * @param user     the logged-in user
     * @param employee whose leave it is
     * @return whether the user may decide
     */
    static boolean canDecide(AuthenticatedUser user, Employee employee) {
        return !isSelf(user, employee) && (user.isAdmin() || isManagerOf(user, employee));
    }

    /**
     * @param user     the logged-in user
     * @param employee an employee
     * @return whether the user is that employee
     */
    static boolean isSelf(AuthenticatedUser user, Employee employee) {
        return employee.getId().equals(user.employeeId());
    }

    private static boolean isManagerOf(AuthenticatedUser user, Employee employee) {
        return employee.getManager() != null && employee.getManager().getId().equals(user.employeeId());
    }
}
