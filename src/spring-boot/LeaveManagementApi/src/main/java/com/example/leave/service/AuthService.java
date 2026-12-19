package com.example.leave.service;

import com.example.leave.dto.ChangePasswordRequest;
import com.example.leave.dto.LoginRequest;
import com.example.leave.dto.TokenResponse;
import com.example.leave.exception.BusinessRuleException;
import com.example.leave.exception.InvalidCredentialsException;
import com.example.leave.security.AuthenticatedUser;

/**
 * Logging in and changing one's password.
 */
public interface AuthService {

    /**
     * @param request email and password
     * @return a token for the following requests
     * @throws InvalidCredentialsException if the email is unknown, the password is wrong, or the employee
     *                                     has left
     */
    TokenResponse login(LoginRequest request);

    /**
     * Replaces the user's own password. Tokens issued before stay valid until they expire.
     *
     * @param user    the logged-in user
     * @param request the current and the new password
     * @throws InvalidCredentialsException if the current password is wrong
     * @throws BusinessRuleException       if the new password is the same as the current one
     */
    void changePassword(AuthenticatedUser user, ChangePasswordRequest request);
}
