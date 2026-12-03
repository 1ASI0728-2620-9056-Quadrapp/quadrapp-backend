package com.upc.quadrapp.notifications.interfaces.rest.resources;

import com.upc.quadrapp.notifications.domain.model.aggregates.NotificationRule;

import java.util.List;

/** Every staff alert rule of a parking lot, one per alert type. */
public record NotificationRulesResource(Long parkingLotId, List<NotificationRuleResource> rules) {

    public record NotificationRuleResource(String alertType, boolean enabled, int minIntervalMinutes) {}

    public static NotificationRulesResource from(Long parkingLotId, List<NotificationRule> rules) {
        return new NotificationRulesResource(parkingLotId, rules.stream()
                .map(rule -> new NotificationRuleResource(rule.alertType().name(), rule.enabled(),
                        rule.minIntervalMinutes()))
                .toList());
    }
}
