package com.upc.quadrapp.notifications.infrastructure.persistence.jpa.entities;

import com.upc.quadrapp.notifications.domain.model.valueobjects.DevicePlatform;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(schema = "notifications", name = "device_tokens")
@Getter
@Setter
@NoArgsConstructor
public class DeviceTokenJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token", nullable = false, unique = true, length = 512)
    private String token;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "platform", nullable = false, length = 7)
    private DevicePlatform platform;

    @Column(name = "valid", nullable = false)
    private boolean valid;

    @Column(name = "registered_at", nullable = false, columnDefinition = "timestamptz")
    private Instant registeredAt;

    @Column(name = "invalidated_at", columnDefinition = "timestamptz")
    private Instant invalidatedAt;
}
