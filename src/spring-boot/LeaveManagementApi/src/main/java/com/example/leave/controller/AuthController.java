package com.example.leave.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.leave.dto.ChangePasswordRequest;
import com.example.leave.dto.LoginRequest;
import com.example.leave.dto.TokenResponse;
import com.example.leave.security.AuthenticatedUser;
import com.example.leave.service.AuthService;

import jakarta.validation.Valid;

/**
 * Logging in and changing one's password.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    /**
     * @param authService checks the credentials
     */
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Exchanges email and password for a token. Open to everyone.
     *
     * @param request email and password
     * @return the token
     */
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /**
     * Replaces the logged-in user's password.
     *
     * @param user    the logged-in user
     * @param request the current and the new password
     */
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(AuthenticatedUser user, @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(user, request);
    }
}
