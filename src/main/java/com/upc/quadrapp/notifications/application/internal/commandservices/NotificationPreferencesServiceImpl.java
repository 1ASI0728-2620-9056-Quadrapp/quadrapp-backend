package com.upc.quadrapp.notifications.application.internal.commandservices;

import com.upc.quadrapp.notifications.application.internal.outboundservices.acl.NotificationsIdentityPort;
import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.NotificationPreferencesPersistencePort;
import com.upc.quadrapp.notifications.domain.model.aggregates.NotificationPreferences;
import com.upc.quadrapp.notifications.domain.model.commands.UpdateNotificationPreferencesCommand;
import com.upc.quadrapp.notifications.domain.model.valueobjects.NotificationLocale;
import com.upc.quadrapp.notifications.domain.services.NotificationPreferencesService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Preferences of the authenticated user; until saved, the defaults in the user's IAM language. */
@Service
public class NotificationPreferencesServiceImpl implements NotificationPreferencesService {

    private final NotificationPreferencesPersistencePort preferences;
    private final NotificationsIdentityPort identity;

    public NotificationPreferencesServiceImpl(NotificationPreferencesPersistencePort preferences,
                                              NotificationsIdentityPort identity) {
        this.preferences = preferences;
        this.identity = identity;
    }

    @Override
    public NotificationPreferences getMine() {
        var user = identity.currentUser();
        return preferences.findByUserId(user.userId())
                .orElseGet(() -> NotificationPreferences.defaults(user.userId(),
                        NotificationLocale.fromTagOrDefault(user.locale())));
    }

    @Override
    @Transactional
    public NotificationPreferences handle(UpdateNotificationPreferencesCommand command) {
        Long userId = identity.currentUser().userId();
        return preferences.save(new NotificationPreferences(
                userId,
                command.pushEnabled(),
                command.saturationAlerts(),
                command.lowArrivalAlerts(),
                command.staleDataAlerts(),
                command.eventAlerts(),
                command.locale()
        ));
    }
}
