package com.upc.quadrapp.notifications.infrastructure.persistence.jpa.adapters;

import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.DeviceTokenPersistencePort;
import com.upc.quadrapp.notifications.domain.model.aggregates.DeviceToken;
import com.upc.quadrapp.notifications.infrastructure.persistence.jpa.entities.DeviceTokenJpaEntity;
import com.upc.quadrapp.notifications.infrastructure.persistence.jpa.repositories.DeviceTokenJpaRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class DeviceTokenPersistenceAdapter implements DeviceTokenPersistencePort {

    private final DeviceTokenJpaRepository repository;

    public DeviceTokenPersistenceAdapter(DeviceTokenJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<DeviceToken> findByToken(String token) {
        return repository.findByToken(token).map(DeviceTokenPersistenceAdapter::toDomain);
    }

    @Override
    public List<DeviceToken> findValidByUserId(Long userId) {
        return repository.findByUserIdAndValidTrue(userId).stream().map(DeviceTokenPersistenceAdapter::toDomain).toList();
    }

    @Override
    public DeviceToken save(DeviceToken token) {
        var entity = new DeviceTokenJpaEntity();
        entity.setId(token.getId());
        entity.setToken(token.getToken());
        entity.setUserId(token.getUserId());
        entity.setPlatform(token.getPlatform());
        entity.setValid(token.isValid());
        entity.setRegisteredAt(token.getRegisteredAt());
        entity.setInvalidatedAt(token.getInvalidatedAt());
        return toDomain(repository.save(entity));
    }

    @Override
    public void deleteByToken(String token) {
        repository.deleteByToken(token);
    }

    private static DeviceToken toDomain(DeviceTokenJpaEntity entity) {
        return new DeviceToken(entity.getId(), entity.getToken(), entity.getUserId(), entity.getPlatform(),
                entity.isValid(), entity.getRegisteredAt(), entity.getInvalidatedAt());
    }
}
