package com.example.leave.dto;

import java.time.LocalDate;

import com.example.leave.entity.LeaveType;
import com.example.leave.validation.InputNormalizer;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Sent to apply for leave or to change a pending request. Rules that need the database or today's date,
 * such as the balance or overlaps, are checked by the service.
 *
 * @param leaveType kind of leave
 * @param startDate first day away
 * @param endDate   last day away, the same as {@code startDate} for a single day
 * @param reason    why, for the person who decides
 */
public record LeaveRequestRequest(
        @NotNull(message = "Leave type is required") LeaveType leaveType,
        @NotNull(message = "Start date is required") LocalDate startDate,
        @NotNull(message = "End date is required") LocalDate endDate,
        @NotBlank(message = "Reason is required")
        @Size(max = 500, message = "Reason can have at most 500 characters") String reason) {

    /** Cleans up the reason, so that validation sees what would be stored. */
    public LeaveRequestRequest {
        reason = InputNormalizer.text(reason);
    }

    /**
     * Checks the order of the two dates. It is reported as {@code dateRange}.
     *
     * @return whether the end date is not before the start date; true if either is missing
     */
    @AssertTrue(message = "End date cannot be before start date")
    public boolean isDateRange() {
        return startDate == null || endDate == null || !endDate.isBefore(startDate);
    }
}
