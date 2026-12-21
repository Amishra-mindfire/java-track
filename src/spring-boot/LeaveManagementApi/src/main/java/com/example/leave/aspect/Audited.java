package com.example.leave.aspect;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method whose every call is written to the audit log by {@link AuditAspect}, whether it succeeds
 * or not. The method itself contains no logging code.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audited {

    /**
     * @return what the method does, as written to the log
     */
    AuditAction value();
}
