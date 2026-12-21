package com.example.leave.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;

import com.example.leave.dto.ChangePasswordRequest;
import com.example.leave.dto.LoginRequest;
import com.example.leave.dto.TokenResponse;
import com.example.leave.security.AuthenticatedUser;
import com.example.leave.service.AuthService;

import jakarta.validation.Valid;

/**
 * Logging in and changing one's password.
 */
@Tag(name = "Authentication", description = "Logging in and changing your password")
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
    @Operation(summary = "Log in", description = "Open to everyone. Returns a token for the Authorize button, valid for 30 minutes.")
    @SecurityRequirements
    @ApiResponse(responseCode = "200", description = "Logged in")
    @ApiResponse(responseCode = "401", description = "Email or password is incorrect, or the employee has left")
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
    @Operation(summary = "Change your own password", description = "Any role. The current password is required. Existing tokens stay valid until they expire.")
    @ApiResponse(responseCode = "204", description = "Changed")
    @ApiResponse(responseCode = "401", description = "The current password is wrong")
    @ApiResponse(responseCode = "422", description = "The new password is the same as the current one")
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(AuthenticatedUser user, @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(user, request);
    }
}
