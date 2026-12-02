package com.upc.quadrapp.notifications.application.internal.outboundservices.persistence;

import com.upc.quadrapp.notifications.domain.model.aggregates.AlertSubscription;

import java.util.List;
import java.util.Optional;

public interface AlertSubscriptionPersistencePort {

    AlertSubscription save(AlertSubscription subscription);

    Optional<AlertSubscription> findByIdAndUserId(Long id, Long userId);

    List<AlertSubscription> findByUserId(Long userId);

    List<AlertSubscription> findActiveByParkingLotId(Long parkingLotId);

    List<AlertSubscription> findActiveByInstitutionId(Long institutionId);

    void delete(Long id);
}
