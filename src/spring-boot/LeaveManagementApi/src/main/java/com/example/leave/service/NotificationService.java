package com.example.leave.service;

import com.example.leave.event.LeaveDecidedEvent;

/**
 * Tells employees what happened to their leave. The rest of the application does not know how they are
 * told, so another channel could be used without changing the leave workflow.
 */
public interface NotificationService {

    /**
     * Tells an employee that their request was approved or rejected.
     *
     * @param event the decision
     */
    void notifyLeaveDecided(LeaveDecidedEvent event);
}
