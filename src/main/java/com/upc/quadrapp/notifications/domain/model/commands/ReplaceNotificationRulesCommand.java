package com.upc.quadrapp.notifications.domain.model.commands;

import com.upc.quadrapp.notifications.domain.model.valueobjects.StaffAlertType;

import java.util.List;
import java.util.Objects;

/**
 * Replaces the whole set of rules of a parking lot (US40): each type left out goes back to the
 * default (on, without minimum interval).
 */
public record ReplaceNotificationRulesCommand(Long parkingLotId, List<Setting> rules) {

    public ReplaceNotificationRulesCommand {
        Objects.requireNonNull(parkingLotId, "Parking lot ID is required.");
        rules = List.copyOf(rules);
    }

    public record Setting(StaffAlertType alertType, boolean enabled, int minIntervalMinutes) {}
}
