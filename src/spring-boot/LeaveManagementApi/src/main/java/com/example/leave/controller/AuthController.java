package com.example.leave.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.leave.dto.LoginRequest;
import com.example.leave.dto.TokenResponse;
import com.example.leave.service.AuthService;

import jakarta.validation.Valid;

/**
 * Logging in.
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
}
