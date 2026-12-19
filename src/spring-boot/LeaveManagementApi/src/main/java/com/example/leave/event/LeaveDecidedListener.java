package com.example.leave.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.example.leave.config.AsyncConfig;
import com.example.leave.service.NotificationService;

/**
 * Notifies the employee after a decision.
 * <ul>
 *   <li>{@code AFTER_COMMIT}: only once the decision is saved. If the transaction is rolled back,
 *       nobody is told about a decision that does not exist.</li>
 *   <li>{@code @Async}: on another thread, so the manager's response does not wait for the email.</li>
 * </ul>
 */
@Component
public class LeaveDecidedListener {

    private static final Logger log = LoggerFactory.getLogger(LeaveDecidedListener.class);

    private final NotificationService notificationService;

    /**
     * @param notificationService informs the employee
     */
    public LeaveDecidedListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /**
     * Sends the notification. A failure is only logged: the decision is already saved and stays valid,
     * and there is no caller left to report to.
     *
     * @param event the decision
     */
    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLeaveDecided(LeaveDecidedEvent event) {
        try {
            notificationService.notifyLeaveDecided(event);
        } catch (RuntimeException ex) {
            // Only the type of the cause: messages from mail servers can contain the address.
            log.error("Notification for leave request {} failed: {}", event.requestId(),
                    NestedExceptionUtils.getMostSpecificCause(ex).getClass().getSimpleName());
        }
    }
}
