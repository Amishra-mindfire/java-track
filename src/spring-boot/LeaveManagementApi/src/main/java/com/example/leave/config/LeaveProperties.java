package com.example.leave.config;

import java.util.EnumSet;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import com.example.leave.entity.LeaveType;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Leave settings from {@code app.leave.*}.
 *
 * @param entitlements days per year for each leave type; every type must be listed
 */
@Validated
@ConfigurationProperties(prefix = "app.leave")
public record LeaveProperties(@NotNull Map<LeaveType, @NotNull @Min(0) @Max(366) Integer> entitlements) {

    /** Stops the startup if a leave type is missing, instead of failing on the first request for it. */
    public LeaveProperties {
        if (entitlements != null && !entitlements.keySet().containsAll(EnumSet.allOf(LeaveType.class))) {
            throw new IllegalArgumentException("app.leave.entitlements must list every leave type: "
                    + EnumSet.allOf(LeaveType.class));
        }
    }

    /**
     * @param type a leave type
     * @return how many days of it an employee gets per year
     */
    public int entitlement(LeaveType type) {
        return entitlements.get(type);
    }
}
