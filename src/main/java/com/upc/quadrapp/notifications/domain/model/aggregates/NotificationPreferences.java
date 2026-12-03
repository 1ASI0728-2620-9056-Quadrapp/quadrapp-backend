package com.upc.quadrapp.notifications.domain.model.aggregates;

import com.upc.quadrapp.notifications.domain.model.valueobjects.AlertType;
import com.upc.quadrapp.notifications.domain.model.valueobjects.NotificationLocale;

import java.util.Objects;

/**
 * Which alerts a user wants and in which language (US24). {@code pushEnabled} switches every
 * alert off at once while the subscriptions are kept (US23, scenario 3).
 * {@code staleDataAlerts} is stored for the app; no alert of that kind is sent yet.
 */
public record NotificationPreferences(
        Long userId,
        boolean pushEnabled,
        boolean saturationAlerts,
        boolean lowArrivalAlerts,
        boolean staleDataAlerts,
        boolean eventAlerts,
        NotificationLocale locale
) {
    public NotificationPreferences {
        Objects.requireNonNull(userId, "User ID is required.");
        Objects.requireNonNull(locale, "locale is required.");
    }

    /** Preferences of a user who never saved any: everything on except campus events. */
    public static NotificationPreferences defaults(Long userId, NotificationLocale locale) {
        return new NotificationPreferences(userId, true, true, true, true, false, locale);
    }

    public boolean allows(AlertType type) {
        if (!pushEnabled) {
            return false;
        }
        return switch (type) {
            case SATURATION -> saturationAlerts;
            case LOW_ARRIVAL -> lowArrivalAlerts;
            case CAMPUS_EVENT -> eventAlerts;
        };
    }
}
