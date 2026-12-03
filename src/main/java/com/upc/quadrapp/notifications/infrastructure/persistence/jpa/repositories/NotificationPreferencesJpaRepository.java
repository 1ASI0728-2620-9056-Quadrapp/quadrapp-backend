package com.upc.quadrapp.notifications.infrastructure.persistence.jpa.repositories;

import com.upc.quadrapp.notifications.infrastructure.persistence.jpa.entities.NotificationPreferencesJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationPreferencesJpaRepository extends JpaRepository<NotificationPreferencesJpaEntity, Long> {
}
