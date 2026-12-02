package com.upc.quadrapp.notifications.application.internal.outboundservices.persistence;

import com.upc.quadrapp.notifications.domain.model.aggregates.DeviceToken;

import java.util.List;
import java.util.Optional;

public interface DeviceTokenPersistencePort {

    Optional<DeviceToken> findByToken(String token);

    List<DeviceToken> findValidByUserId(Long userId);

    DeviceToken save(DeviceToken token);

    void deleteByToken(String token);
}
