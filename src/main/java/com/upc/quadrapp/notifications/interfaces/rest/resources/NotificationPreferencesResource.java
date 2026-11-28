package com.upc.quadrapp.notifications.interfaces.rest.resources;

import com.upc.quadrapp.notifications.domain.model.aggregates.NotificationPreferences;
import jakarta.validation.constraints.NotNull;

/** {@code locale} is "en-US" or "es-419". PUT replaces every field. */
public record NotificationPreferencesResource(
        @NotNull Boolean pushEnabled,
        @NotNull Boolean saturationAlerts,
        @NotNull Boolean lowArrivalAlerts,
        @NotNull Boolean staleDataAlerts,
        @NotNull Boolean eventAlerts,
        @NotNull String locale
) {
    public static NotificationPreferencesResource from(NotificationPreferences preferences) {
        return new NotificationPreferencesResource(preferences.pushEnabled(), preferences.saturationAlerts(),
                preferences.lowArrivalAlerts(), preferences.staleDataAlerts(), preferences.eventAlerts(),
                preferences.locale().tag());
    }
}
