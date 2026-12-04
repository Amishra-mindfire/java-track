package com.example.tasks.aop;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Logs how long each service method takes, without changing the service code.
 * <p>
 * {@code @Aspect} marks this class as holding advice, and {@code @Component} registers it as a bean
 * so Spring applies it. Spring wraps the matching beans in proxies; only calls that go through a
 * proxy (from another bean) are timed.
 */
@Aspect
@Component
public class LoggingAspect {

    /** Logger for this class; timings are logged at DEBUG, so they appear only where that level is on. */
    private static final Logger log = LoggerFactory.getLogger(LoggingAspect.class);

    /**
     * Creates the aspect. Spring calls this once at startup to create the singleton bean.
     */
    public LoggingAspect() {
    }

    /**
     * Times every method in the service package.
     * <p>
     * {@code @Around} wraps the call: code before {@code proceed()} runs first, {@code proceed()} runs
     * the real method, and the {@code finally} block runs afterwards even if the method throws. The
     * pointcut expression {@code execution(* com.example.tasks.service.*.*(..))} means any return type,
     * any class in that package, any method, any arguments.
     *
     * @param joinPoint the intercepted call, used to run the real method and read its name
     * @return whatever the real method returned
     * @throws Throwable anything the real method throws, passed on unchanged
     */
    @Around("execution(* com.example.tasks.service.*.*(..))")
    public Object logExecutionTime(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.nanoTime();
        try {
            return joinPoint.proceed();
        } finally {
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            log.debug("{} took {} ms", joinPoint.getSignature().toShortString(), elapsedMs);
        }
    }
}
