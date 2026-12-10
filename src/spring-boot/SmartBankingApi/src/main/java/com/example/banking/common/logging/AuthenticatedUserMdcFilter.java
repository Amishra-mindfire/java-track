package com.example.banking.common.logging;

import java.io.IOException;

import org.slf4j.MDC;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Puts the authenticated user's login name into the MDC, so log lines show who made the request.
 * <p>
 * The user is only known after the JWT has been verified, so this filter is placed inside the
 * Spring Security chain right after the bearer-token filter (see {@code SecurityConfig}). It is
 * deliberately not a {@code @Component}: Spring Boot would otherwise also register it as a normal
 * servlet filter, running before security when no user is known yet.
 * <p>
 * It does not clear the MDC: {@link RequestLoggingFilter} wraps the whole request and clears it
 * after logging the summary line, which then still shows the user.
 */
public class AuthenticatedUserMdcFilter extends OncePerRequestFilter {

    /**
     * Copies the user name from the security context into the MDC and continues the chain.
     *
     * @param request  the incoming request
     * @param response the outgoing response
     * @param chain    the remaining filters and finally the controller
     * @throws ServletException if a later filter or the controller fails
     * @throws IOException      if reading or writing the request fails
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            MDC.put(MdcKeys.USER, authentication.getName());
        }
        chain.doFilter(request, response);
    }
}
