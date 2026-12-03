package com.upc.quadrapp.notifications.infrastructure.persistence.jpa.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(schema = "notifications", name = "notification_preferences")
@Getter
@Setter
@NoArgsConstructor
public class NotificationPreferencesJpaEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "push_enabled", nullable = false)
    private boolean pushEnabled;

    @Column(name = "saturation_alerts", nullable = false)
    private boolean saturationAlerts;

    @Column(name = "low_arrival_alerts", nullable = false)
    private boolean lowArrivalAlerts;

    @Column(name = "stale_data_alerts", nullable = false)
    private boolean staleDataAlerts;

    @Column(name = "event_alerts", nullable = false)
    private boolean eventAlerts;

    @Column(name = "locale", nullable = false, length = 6)
    private String locale;

    @Column(name = "updated_at", nullable = false, columnDefinition = "timestamptz")
    private Instant updatedAt;
}
