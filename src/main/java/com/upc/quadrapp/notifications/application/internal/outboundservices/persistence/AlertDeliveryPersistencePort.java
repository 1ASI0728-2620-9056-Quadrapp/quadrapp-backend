package com.upc.quadrapp.notifications.application.internal.outboundservices.persistence;

import com.upc.quadrapp.notifications.domain.model.valueobjects.AlertType;

import java.time.Instant;

/** Remembers which conditions were already alerted, so the same one is never sent twice (US23, scenario 4). */
public interface AlertDeliveryPersistencePort {

    /** Records the condition for the user; false when it was already recorded (also by another replica). */
    boolean recordIfNew(Long userId, Long parkingLotId, AlertType type, String conditionKey, Instant sentAt);

    int deleteSentBefore(Instant cutoff);
}
