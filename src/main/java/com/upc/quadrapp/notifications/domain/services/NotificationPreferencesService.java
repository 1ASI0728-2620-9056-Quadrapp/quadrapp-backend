package com.upc.quadrapp.notifications.domain.services;

import com.upc.quadrapp.notifications.domain.model.aggregates.NotificationPreferences;
import com.upc.quadrapp.notifications.domain.model.commands.UpdateNotificationPreferencesCommand;

public interface NotificationPreferencesService {

    /** The preferences of the authenticated user, or the defaults if never saved. */
    NotificationPreferences getMine();

    NotificationPreferences handle(UpdateNotificationPreferencesCommand command);
}
