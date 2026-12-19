package com.example.leave.util;

import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * Counts the days of a leave that are taken from the balance.
 */
public final class WorkingDays {

    private WorkingDays() {
        // static methods only
    }

    /**
     * Counts the days from {@code start} to {@code end}, both included, without Saturdays and Sundays.
     * A leave from Friday to Monday therefore costs 2 days.
     *
     * @param start first day; not after {@code end}
     * @param end   last day
     * @return the number of weekdays, 0 if the period is only a weekend
     */
    public static int between(LocalDate start, LocalDate end) {
        int days = 0;
        for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
            if (day.getDayOfWeek() != DayOfWeek.SATURDAY && day.getDayOfWeek() != DayOfWeek.SUNDAY) {
                days++;
            }
        }
        return days;
    }
}
