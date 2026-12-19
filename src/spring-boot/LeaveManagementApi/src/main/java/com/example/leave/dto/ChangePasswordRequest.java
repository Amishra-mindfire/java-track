package com.example.leave.dto;

import com.example.leave.validation.ValidPassword;

import jakarta.validation.constraints.NotBlank;

/**
 * Sent by a user to replace their own password.
 *
 * @param currentPassword the password they use now, so a stolen token alone cannot change it
 * @param newPassword     the password to use from now on
 */
public record ChangePasswordRequest(
        @NotBlank(message = "Current password is required") String currentPassword,
        @NotBlank(message = "New password is required") @ValidPassword String newPassword) {

    /** Keeps the passwords out of logs and error messages that print this object. */
    @Override
    public String toString() {
        return "ChangePasswordRequest[****]";
    }
}
