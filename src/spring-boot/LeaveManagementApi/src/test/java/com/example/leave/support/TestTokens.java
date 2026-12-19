package com.example.leave.support;

import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.example.leave.entity.Role;
import com.example.leave.security.JwtTokenService;

/**
 * Adds a real, signed token to a MockMvc request, so tests go through the same checks as real clients.
 */
@Component
public class TestTokens {

    private final JwtTokenService tokenService;

    /**
     * @param tokenService the application's token creator
     */
    public TestTokens(JwtTokenService tokenService) {
        this.tokenService = tokenService;
    }

    /**
     * @param employeeId the user
     * @param role       their role
     * @return adds {@code Authorization: Bearer <token>} to the request
     */
    public RequestPostProcessor as(Long employeeId, Role role) {
        String token = tokenService.issue(employeeId, role).accessToken();
        return request -> {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            return request;
        };
    }
}
