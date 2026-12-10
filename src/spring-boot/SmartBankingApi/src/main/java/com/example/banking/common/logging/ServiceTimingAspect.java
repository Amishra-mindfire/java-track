package com.example.banking.common.logging;

import java.time.Duration;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Measures every service method and logs how long it took, without a single line of timing code
 * in the services themselves (a cross-cutting concern, handled with AOP).
 * <ul>
 *   <li>Normal calls are logged at DEBUG, visible with the {@code dev} profile.</li>
 *   <li>Calls slower than {@code banking.logging.slow-call-threshold} are logged at WARN, always
 *       visible, because a slow money movement usually means lock waiting or an exhausted pool.</li>
 * </ul>
 * {@code @Aspect} marks the class as holding advice; {@code @Component} registers it so Spring
 * wraps the matching beans in proxies. Only calls that go through a proxy (from another bean) are
 * measured; a service calling its own private helper is not.
 */
@Aspect
@Component
public class ServiceTimingAspect {

    private static final Logger log = LoggerFactory.getLogger(ServiceTimingAspect.class);

    private final long slowCallThresholdMs;

    /**
     * @param slowCallThreshold calls taking longer than this are logged as warnings
     */
    public ServiceTimingAspect(@Value("${banking.logging.slow-call-threshold:500ms}") Duration slowCallThreshold) {
        this.slowCallThresholdMs = slowCallThreshold.toMillis();
    }

    /**
     * Wraps each call to a class in any {@code ..service..} package of the application.
     * <p>
     * {@code within(com.example.banking..service..*)} matches every class in those packages; code
     * before {@code proceed()} runs first, {@code proceed()} runs the real method, and the
     * {@code finally} block runs afterwards even if the method throws.
     *
     * @param joinPoint the intercepted call
     * @return whatever the real method returned
     * @throws Throwable anything the real method throws, passed on unchanged
     */
    @Around("within(com.example.banking..service..*)")
    public Object timeServiceCall(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.nanoTime();
        String outcome = "ok";
        try {
            return joinPoint.proceed();
        } catch (Throwable ex) {
            outcome = "threw " + ex.getClass().getSimpleName();
            throw ex;
        } finally {
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            String method = joinPoint.getSignature().toShortString();
            if (elapsedMs > slowCallThresholdMs) {
                log.warn("Slow call: {} took {} ms ({})", method, elapsedMs, outcome);
            } else {
                log.debug("{} took {} ms ({})", method, elapsedMs, outcome);
            }
        }
    }
}
