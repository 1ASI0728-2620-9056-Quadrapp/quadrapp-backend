package com.upc.quadrapp.notifications.interfaces.rest.resources;

import java.util.List;

/**
 * Body of PUT: the full set of rules. Fields are wrapper types so a missing one is answered with
 * 400 naming it instead of a silent default.
 */
public record ReplaceNotificationRulesResource(List<Rule> rules) {

    public record Rule(String alertType, Boolean enabled, Integer minIntervalMinutes) {}
}
