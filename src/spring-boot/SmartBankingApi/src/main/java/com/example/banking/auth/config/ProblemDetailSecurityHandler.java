package com.example.banking.auth.config;

import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Sends security errors (401 and 403) in the same ProblemDetail JSON as every other error.
 * <p>
 * Security filters run <em>before</em> Spring MVC, so {@code @RestControllerAdvice} would never see
 * their exceptions. This class hands them to Spring MVC's {@link HandlerExceptionResolver}, which
 * calls the matching handler in {@code GlobalExceptionHandler}; the error format is therefore
 * defined in one place only.
 */
public class ProblemDetailSecurityHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final HandlerExceptionResolver exceptionResolver;

    /**
     * @param exceptionResolver Spring MVC's exception resolver
     */
    public ProblemDetailSecurityHandler(HandlerExceptionResolver exceptionResolver) {
        this.exceptionResolver = exceptionResolver;
    }

    /**
     * Called when a request has no token, or an invalid or expired one.
     *
     * @param request       the rejected request
     * @param response      the response to write the 401 to
     * @param authException why authentication failed
     */
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) {
        // Standard header telling the client which authentication scheme to use.
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        exceptionResolver.resolveException(request, response, null, authException);
    }

    /**
     * Called when a valid token lacks the role a URL needs.
     *
     * @param request               the rejected request
     * @param response              the response to write the 403 to
     * @param accessDeniedException why access was denied
     */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) {
        exceptionResolver.resolveException(request, response, null, accessDeniedException);
    }
}
