package com.example.leave.aspect;

import java.lang.reflect.RecordComponent;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.example.leave.exception.LeaveManagementException;
import com.example.leave.security.AuthenticatedUser;

/**
 * Writes one line to the audit log for every call of an {@link Audited} method:
 * <pre>
 * action=APPROVE_LEAVE target=30 actor=7 outcome=SUCCESS
 * action=APPROVE_LEAVE target=30 actor=9 outcome=REFUSED reason=ForbiddenException
 * </pre>
 * <ul>
 *   <li>The logger is named {@code AUDIT}, so its lines are easy to find, or to send to a separate file.</li>
 *   <li>Its order puts it outside the transaction, so SUCCESS is written only after the commit worked.</li>
 *   <li>Only IDs are written, never names, emails or passwords.</li>
 * </ul>
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class AuditAspect {

    private static final Logger audit = LoggerFactory.getLogger("AUDIT");

    /**
     * Runs the method and records the outcome.
     *
     * @param call    the intercepted method
     * @param audited the annotation, with the action
     * @return what the method returned
     * @throws Throwable whatever the method threw, unchanged
     */
    @Around("@annotation(audited)")
    public Object record(ProceedingJoinPoint call, Audited audited) throws Throwable {
        String actor = actor(call.getArgs());
        Object result;
        try {
            result = call.proceed();
        } catch (LeaveManagementException | AccessDeniedException ex) {
            // A rule refused the action: expected, but worth knowing who tried.
            audit.info("action={} target={} actor={} outcome=REFUSED reason={}", audited.value(),
                    target(call.getArgs(), null), actor, ex.getClass().getSimpleName());
            throw ex;
        } catch (Throwable ex) {
            audit.warn("action={} target={} actor={} outcome=FAILED reason={}", audited.value(),
                    target(call.getArgs(), null), actor, ex.getClass().getSimpleName());
            throw ex;
        }
        audit.info("action={} target={} actor={} outcome=SUCCESS", audited.value(),
                target(call.getArgs(), result), actor);
        return result;
    }

    /**
     * The user: from a parameter if the method takes one, otherwise from the request's token. Without
     * either, the application itself acted, e.g. creating the first administrator at startup.
     */
    private static String actor(Object[] args) {
        for (Object arg : args) {
            if (arg instanceof AuthenticatedUser user) {
                return user.employeeId().toString();
            }
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.isAuthenticated() ? authentication.getName() : "system";
    }

    /**
     * What the action was about: the first ID among the parameters, or else the ID of the returned object,
     * e.g. the new employee. "-" if there is neither.
     */
    private static String target(Object[] args, Object result) {
        for (Object arg : args) {
            if (arg instanceof Long id) {
                return id.toString();
            }
        }
        if (result instanceof Record record) {
            for (RecordComponent component : record.getClass().getRecordComponents()) {
                if (component.getName().equals("id")) {
                    try {
                        return String.valueOf(component.getAccessor().invoke(record));
                    } catch (ReflectiveOperationException ex) {
                        return "-";
                    }
                }
            }
        }
        return "-";
    }
}
