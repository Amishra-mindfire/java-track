package com.example.leave.aspect;

import java.time.Duration;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Measures how long every service method takes, without any timing code in the services.
 * <ul>
 *   <li>Every call is logged at DEBUG, which DEV and QA show.</li>
 *   <li>A call slower than {@code app.logging.slow-call-threshold} is logged at WARN, which PROD shows
 *       too. In this application a slow call usually means waiting for a lock or for the database.</li>
 * </ul>
 * The highest order puts this aspect outside the transaction, so the time includes the commit.
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ExecutionTimeAspect {

    private static final Logger log = LoggerFactory.getLogger(ExecutionTimeAspect.class);

    private final long slowCallMillis;

    /**
     * @param slowCallThreshold calls that take longer are logged as warnings
     */
    public ExecutionTimeAspect(@Value("${app.logging.slow-call-threshold:500ms}") Duration slowCallThreshold) {
        this.slowCallMillis = slowCallThreshold.toMillis();
    }

    /**
     * Runs the real method and logs how long it took, also when it throws.
     *
     * @param call the intercepted service method
     * @return what the method returned
     * @throws Throwable whatever the method threw, unchanged
     */
    @Around("within(com.example.leave.service..*)")
    public Object time(ProceedingJoinPoint call) throws Throwable {
        long start = System.nanoTime();
        String outcome = "ok";
        try {
            return call.proceed();
        } catch (Throwable ex) {
            outcome = ex.getClass().getSimpleName();
            throw ex;
        } finally {
            long millis = (System.nanoTime() - start) / 1_000_000;
            // Only the method name: the arguments can contain passwords or personal data.
            String method = call.getSignature().getDeclaringType().getSimpleName() + "." + call.getSignature().getName();
            if (millis > slowCallMillis) {
                log.warn("Slow call: {} took {} ms ({})", method, millis, outcome);
            } else {
                log.debug("{} took {} ms ({})", method, millis, outcome);
            }
        }
    }
}
