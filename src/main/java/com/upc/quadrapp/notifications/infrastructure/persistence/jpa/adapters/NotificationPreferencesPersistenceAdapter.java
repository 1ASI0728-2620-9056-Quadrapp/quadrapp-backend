package com.upc.quadrapp.notifications.infrastructure.persistence.jpa.adapters;

import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.NotificationPreferencesPersistencePort;
import com.upc.quadrapp.notifications.domain.model.aggregates.NotificationPreferences;
import com.upc.quadrapp.notifications.domain.model.valueobjects.NotificationLocale;
import com.upc.quadrapp.notifications.infrastructure.persistence.jpa.entities.NotificationPreferencesJpaEntity;
import com.upc.quadrapp.notifications.infrastructure.persistence.jpa.repositories.NotificationPreferencesJpaRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;

@Component
public class NotificationPreferencesPersistenceAdapter implements NotificationPreferencesPersistencePort {

    private final NotificationPreferencesJpaRepository repository;

    public NotificationPreferencesPersistenceAdapter(NotificationPreferencesJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<NotificationPreferences> findByUserId(Long userId) {
        return repository.findById(userId).map(NotificationPreferencesPersistenceAdapter::toDomain);
    }

    @Override
    public NotificationPreferences save(NotificationPreferences preferences) {
        var entity = new NotificationPreferencesJpaEntity();
        entity.setUserId(preferences.userId());
        entity.setPushEnabled(preferences.pushEnabled());
        entity.setSaturationAlerts(preferences.saturationAlerts());
        entity.setLowArrivalAlerts(preferences.lowArrivalAlerts());
        entity.setStaleDataAlerts(preferences.staleDataAlerts());
        entity.setEventAlerts(preferences.eventAlerts());
        entity.setLocale(preferences.locale().tag());
        entity.setUpdatedAt(Instant.now());
        return toDomain(repository.save(entity));
    }

    private static NotificationPreferences toDomain(NotificationPreferencesJpaEntity entity) {
        return new NotificationPreferences(entity.getUserId(), entity.isPushEnabled(), entity.isSaturationAlerts(),
                entity.isLowArrivalAlerts(), entity.isStaleDataAlerts(), entity.isEventAlerts(),
                NotificationLocale.fromTag(entity.getLocale()));
    }
}
