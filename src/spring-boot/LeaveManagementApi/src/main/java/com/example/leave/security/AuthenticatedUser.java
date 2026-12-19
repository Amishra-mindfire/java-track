package com.example.leave.security;

import com.example.leave.entity.Role;

/**
 * The user who sent the current request, as stated in their token. Controllers pass it to the services,
 * which decide whose data the user may see or change.
 *
 * @param employeeId the user's employee ID
 * @param role       the user's role
 */
public record AuthenticatedUser(Long employeeId, Role role) {

    /**
     * @return whether the user is an administrator
     */
    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
