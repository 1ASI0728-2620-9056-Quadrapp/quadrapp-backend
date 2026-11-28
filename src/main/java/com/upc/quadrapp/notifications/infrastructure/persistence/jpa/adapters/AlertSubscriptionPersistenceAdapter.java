package com.upc.quadrapp.notifications.infrastructure.persistence.jpa.adapters;

import com.upc.quadrapp.notifications.application.internal.outboundservices.persistence.AlertSubscriptionPersistencePort;
import com.upc.quadrapp.notifications.domain.model.aggregates.AlertSubscription;
import com.upc.quadrapp.notifications.domain.model.valueobjects.WeeklyTimeSlot;
import com.upc.quadrapp.notifications.infrastructure.persistence.jpa.entities.AlertSubscriptionJpaEntity;
import com.upc.quadrapp.notifications.infrastructure.persistence.jpa.repositories.AlertSubscriptionJpaRepository;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
public class AlertSubscriptionPersistenceAdapter implements AlertSubscriptionPersistencePort {

    private final AlertSubscriptionJpaRepository repository;

    public AlertSubscriptionPersistenceAdapter(AlertSubscriptionJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public AlertSubscription save(AlertSubscription subscription) {
        return toDomain(repository.saveAndFlush(toJpa(subscription)));
    }

    @Override
    public Optional<AlertSubscription> findByIdAndUserId(Long id, Long userId) {
        return repository.findByIdAndUserId(id, userId).map(AlertSubscriptionPersistenceAdapter::toDomain);
    }

    @Override
    public List<AlertSubscription> findByUserId(Long userId) {
        return repository.findByUserIdOrderById(userId).stream().map(AlertSubscriptionPersistenceAdapter::toDomain).toList();
    }

    @Override
    public List<AlertSubscription> findActiveByParkingLotId(Long parkingLotId) {
        return repository.findByParkingLotIdAndActiveTrue(parkingLotId).stream()
                .map(AlertSubscriptionPersistenceAdapter::toDomain).toList();
    }

    @Override
    public List<AlertSubscription> findActiveByInstitutionId(Long institutionId) {
        return repository.findByInstitutionIdAndActiveTrue(institutionId).stream()
                .map(AlertSubscriptionPersistenceAdapter::toDomain).toList();
    }

    @Override
    public void delete(Long id) {
        repository.deleteById(id);
    }

    private static AlertSubscriptionJpaEntity toJpa(AlertSubscription subscription) {
        var entity = new AlertSubscriptionJpaEntity();
        entity.setId(subscription.getId());
        entity.setUserId(subscription.getUserId());
        entity.setInstitutionId(subscription.getInstitutionId());
        entity.setParkingLotId(subscription.getParkingLotId());
        entity.setDays(subscription.getSlot().days().stream()
                .map(day -> String.valueOf(day.getValue()))
                .collect(Collectors.joining(",")));
        entity.setStartTime(subscription.getSlot().from());
        entity.setEndTime(subscription.getSlot().to());
        entity.setActive(subscription.isActive());
        entity.setCreatedAt(subscription.getCreatedAt());
        entity.setUpdatedAt(subscription.getUpdatedAt());
        return entity;
    }

    private static AlertSubscription toDomain(AlertSubscriptionJpaEntity entity) {
        var days = Arrays.stream(entity.getDays().split(","))
                .map(value -> DayOfWeek.of(Integer.parseInt(value)))
                .collect(Collectors.toSet());
        return new AlertSubscription(entity.getId(), entity.getUserId(), entity.getInstitutionId(),
                entity.getParkingLotId(), new WeeklyTimeSlot(days, entity.getStartTime(), entity.getEndTime()),
                entity.isActive(), entity.getCreatedAt(), entity.getUpdatedAt());
    }
}
