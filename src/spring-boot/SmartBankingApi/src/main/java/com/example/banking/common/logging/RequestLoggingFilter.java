package com.example.banking.common.logging;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Gives every HTTP request a correlation ID and logs one summary line when it finishes, e.g.
 * {@code POST /api/accounts/SB00000001/withdraw -> 422 in 14 ms}.
 * <p>
 * The ID is taken from the client's {@code X-Request-Id} header when it is well-formed (so a
 * front-end or gateway can trace a call end to end), otherwise a new UUID is generated. It goes into
 * the MDC, so every log line of the request shows it, and back to the client in the response header,
 * so a user reporting a problem can quote it.
 * <p>
 * {@code @Order(HIGHEST_PRECEDENCE)} runs this filter before Spring Security, so even requests
 * rejected with 401 are logged with an ID.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    /** Header that carries the correlation ID in both directions. */
    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    /**
     * Accepted client IDs: letters, digits and hyphens, at most 64 characters. Anything else is
     * replaced, so a client cannot inject line breaks or fake entries into the log.
     */
    private static final Pattern SAFE_REQUEST_ID = Pattern.compile("^[A-Za-z0-9-]{1,64}$");

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    /**
     * Sets up the MDC, runs the rest of the chain, logs the outcome and always clears the MDC.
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
        long start = System.nanoTime();
        String requestId = resolveRequestId(request.getHeader(REQUEST_ID_HEADER));
        MDC.put(MdcKeys.REQUEST_ID, requestId);
        MDC.put(MdcKeys.USER, "anonymous");
        response.setHeader(REQUEST_ID_HEADER, requestId);
        try {
            chain.doFilter(request, response);
        } finally {
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            log.info("{} {} -> {} in {} ms", request.getMethod(), request.getRequestURI(),
                    response.getStatus(), elapsedMs);
            // Server threads are reused for later requests: without this, the next request on this
            // thread would start with the previous request's ID and user in its log lines.
            MDC.clear();
        }
    }

    /** Reuses a safe client-supplied ID or creates a new one. */
    private static String resolveRequestId(String fromClient) {
        if (fromClient != null && SAFE_REQUEST_ID.matcher(fromClient).matches()) {
            return fromClient;
        }
        return UUID.randomUUID().toString();
    }
}
