package com.upc.quadrapp.notifications.domain.model.commands;

import com.upc.quadrapp.notifications.domain.model.valueobjects.NotificationLocale;

public record UpdateNotificationPreferencesCommand(
        boolean pushEnabled,
        boolean saturationAlerts,
        boolean lowArrivalAlerts,
        boolean staleDataAlerts,
        boolean eventAlerts,
        NotificationLocale locale
) {}
