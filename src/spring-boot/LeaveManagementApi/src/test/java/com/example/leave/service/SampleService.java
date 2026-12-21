package com.example.leave.service;

import com.example.leave.aspect.AuditAction;
import com.example.leave.aspect.Audited;
import com.example.leave.exception.ForbiddenException;
import com.example.leave.security.AuthenticatedUser;

/**
 * Stand-in for a service in aspect tests. It lives in the service package, so the aspects' pointcuts
 * match it exactly as they match the real services.
 */
public class SampleService {

    /**
     * @param name any text
     * @return a greeting containing it
     */
    public String greet(String name) {
        return "Hello " + name;
    }

    /**
     * An audited action that succeeds.
     *
     * @param id   the target
     * @param user who acts
     * @return the target again
     */
    @Audited(AuditAction.APPROVE_LEAVE)
    public Long approve(Long id, AuthenticatedUser user) {
        return id;
    }

    /**
     * An audited action that creates something and returns it with its new ID.
     *
     * @return the created object
     */
    @Audited(AuditAction.CREATE_EMPLOYEE)
    public Created create() {
        return new Created(42L, "asha@example.com");
    }

    /**
     * An audited action that a rule refuses.
     *
     * @param id   the target
     * @param user who acts
     */
    @Audited(AuditAction.CANCEL_LEAVE)
    public void refuse(Long id, AuthenticatedUser user) {
        throw new ForbiddenException("Not yours.");
    }

    /**
     * Something created by {@link #create()}.
     *
     * @param id    its ID
     * @param email personal data that must not reach the audit log
     */
    public record Created(Long id, String email) {
    }

    /** Always fails. */
    public void fail() {
        throw new IllegalStateException("boom");
    }
}
