package com.example.leave.dto;

import com.example.leave.entity.Role;

import jakarta.validation.constraints.NotNull;

/**
 * Sent by an administrator to give an employee another role.
 *
 * @param role the new role
 */
public record ChangeRoleRequest(@NotNull(message = "Role is required") Role role) {
}
