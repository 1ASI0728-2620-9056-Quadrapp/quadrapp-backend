package com.upc.quadrapp.notifications.domain.model.aggregates;

import com.upc.quadrapp.notifications.domain.model.valueobjects.InvalidNotificationRuleException;
import com.upc.quadrapp.notifications.domain.model.valueobjects.StaffAlertType;

import java.util.Objects;

/**
 * Rule an administrator sets for one staff alert type of a parking lot (US40): whether the type is
 * on and the minimum minutes between two alerts of that type to the same person. There is one
 * rule per parking lot and type; without one, the type is on and has no minimum interval.
 */
public record NotificationRule(
        Long parkingLotId,
        Long institutionId,
        StaffAlertType alertType,
        boolean enabled,
        int minIntervalMinutes
) {
    public static final int MAX_INTERVAL_MINUTES = 1440;

    public NotificationRule {
        Objects.requireNonNull(parkingLotId, "Parking lot ID is required.");
        Objects.requireNonNull(institutionId, "Institution ID is required.");
        if (alertType == null) {
            throw new InvalidNotificationRuleException("alertType", "alertType is required.");
        }
        if (minIntervalMinutes < 0 || minIntervalMinutes > MAX_INTERVAL_MINUTES) {
            throw new InvalidNotificationRuleException("minIntervalMinutes",
                    "minIntervalMinutes must be between 0 and " + MAX_INTERVAL_MINUTES + ".");
        }
    }

    /** The rule of a type nobody configured: on, without minimum interval. */
    public static NotificationRule defaults(Long parkingLotId, Long institutionId, StaffAlertType alertType) {
        return new NotificationRule(parkingLotId, institutionId, alertType, true, 0);
    }
}
