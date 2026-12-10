package com.example.banking.common.logging;

/**
 * Names of the MDC (Mapped Diagnostic Context) entries this application sets.
 * <p>
 * The MDC is a per-thread map that Logback can print in every log line ({@code %X{requestId}} in
 * {@code logback-spring.xml}). Because a servlet container serves each request on one thread, values
 * put there at the start of a request appear on every line logged while handling it, without passing
 * them to each method.
 */
public final class MdcKeys {

    /** Correlation ID of the current HTTP request; also returned in the {@code X-Request-Id} header. */
    public static final String REQUEST_ID = "requestId";

    /** Login name of the authenticated user, or {@code anonymous}. */
    public static final String USER = "user";

    private MdcKeys() {
        // constants only
    }
}
