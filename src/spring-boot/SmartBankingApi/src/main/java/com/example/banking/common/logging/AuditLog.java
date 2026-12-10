package com.example.banking.common.logging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Writes audit events (money movements, logins, account status changes) to the {@code AUDIT}
 * logger, which {@code logback-spring.xml} sends to its own file, {@code audit.log}.
 * <p>
 * Events are written <em>after the database transaction commits</em>. If an event were logged as
 * soon as the code ran, a later rollback would leave the audit file claiming a transfer happened
 * that the database never saved. When no transaction is active, the event is logged immediately.
 * <p>
 * Messages use SLF4J placeholders ({@code {}}), never string concatenation, and must never contain
 * passwords, password hashes or tokens.
 */
public final class AuditLog {

    /** Named logger instead of a class logger, so the audit trail can be routed on its own. */
    private static final Logger AUDIT = LoggerFactory.getLogger("AUDIT");

    private AuditLog() {
        // static helpers only
    }

    /**
     * Logs an event at INFO once the current transaction has committed.
     *
     * @param message SLF4J message with {@code {}} placeholders, e.g. {@code "TRANSFER {} -> {} amount={}"}
     * @param args    values for the placeholders
     */
    public static void info(String message, Object... args) {
        afterCommit(() -> AUDIT.info(message, args));
    }

    /**
     * Logs a refused or suspicious event at WARN once the current transaction has committed.
     *
     * @param message SLF4J message with {@code {}} placeholders
     * @param args    values for the placeholders
     */
    public static void warn(String message, Object... args) {
        afterCommit(() -> AUDIT.warn(message, args));
    }

    /**
     * Runs the logging action after commit, or now if there is no transaction. The MDC is still
     * set at that point, because the commit happens on the same thread before the request ends.
     */
    private static void afterCommit(Runnable logAction) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    logAction.run();
                }
            });
        } else {
            logAction.run();
        }
    }
}
