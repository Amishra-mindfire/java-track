package com.example.leave.logging;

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
 * Gives each request an ID and logs one line when it is finished, such as
 * {@code GET /api/employees/7 -> 404 in 12 ms}.
 * <p>
 * The ID is put into the MDC, a per-thread map that the log pattern reads, so it appears on every line
 * logged for the request. It is also returned in the {@code X-Request-Id} header: a user who reports a
 * problem can quote it, and searching the log for it shows everything that happened.
 * <p>
 * The filter runs before all others, so requests that security refuses are logged as well.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    /** Header with the request ID, in the request (optional) and in the response. */
    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    /** MDC key of the request ID; {@code logging.pattern.correlation} refers to it. */
    public static final String REQUEST_ID_KEY = "requestId";

    /** An ID sent by the client must match this, so nobody can write fake lines into the log with it. */
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    /**
     * Skips the health endpoint. Monitoring calls it every few seconds, which would bury the real
     * requests in the log.
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/actuator/");
    }

    /** Sets the ID, lets the request continue, then logs the result. */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        String requestId = requestId(request);
        MDC.put(REQUEST_ID_KEY, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);
        try {
            chain.doFilter(request, response);
        } finally {
            long millis = (System.nanoTime() - start) / 1_000_000;
            // The query string is left out, because a search can contain personal data.
            log.info("{} {} -> {} in {} ms", request.getMethod(), request.getRequestURI(),
                    response.getStatus(), millis);
            // The server reuses the thread, so the ID must not stay behind for the next request.
            MDC.remove(REQUEST_ID_KEY);
        }
    }

    /** Keeps a safe ID sent by the client, so a call can be followed across systems, or creates one. */
    private static String requestId(HttpServletRequest request) {
        String sent = request.getHeader(REQUEST_ID_HEADER);
        return sent != null && SAFE_ID.matcher(sent).matches() ? sent : UUID.randomUUID().toString();
    }
}
