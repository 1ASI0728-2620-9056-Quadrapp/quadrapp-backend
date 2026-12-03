package com.upc.quadrapp.notifications.application.internal.outboundservices.persistence;

import com.upc.quadrapp.notifications.domain.model.aggregates.NotificationPreferences;

import java.util.Optional;

public interface NotificationPreferencesPersistencePort {

    Optional<NotificationPreferences> findByUserId(Long userId);

    NotificationPreferences save(NotificationPreferences preferences);
}
