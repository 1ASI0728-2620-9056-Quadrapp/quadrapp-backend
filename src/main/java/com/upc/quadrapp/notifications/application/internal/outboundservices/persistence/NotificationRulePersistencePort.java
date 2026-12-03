package com.upc.quadrapp.notifications.application.internal.outboundservices.persistence;

import com.upc.quadrapp.notifications.domain.model.aggregates.NotificationRule;

import java.util.List;

public interface NotificationRulePersistencePort {

    List<NotificationRule> findByParkingLotId(Long parkingLotId);

    /** Deletes every rule of the parking lot and saves the given ones, in the caller's transaction. */
    void replace(Long parkingLotId, List<NotificationRule> rules);
}
