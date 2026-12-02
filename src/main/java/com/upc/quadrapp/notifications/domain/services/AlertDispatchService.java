package com.upc.quadrapp.notifications.domain.services;

import java.math.BigDecimal;
import java.time.Instant;

/** Turns the events of other contexts into alerts for the users who asked for them. */
public interface AlertDispatchService {

    int onSaturationForecasted(Long institutionId, Long parkingLotId, Instant saturationExpectedAt,
                               BigDecimal expectedOccupancyPct);

    int onLowArrivalAdvice(Long userId, Long parkingLotId, int etaMinutes, BigDecimal probabilityOfSpace,
                           Instant generatedAt);

    int onCampusEvent(Long campusEventId, Long institutionId, Long parkingLotId, Instant startAt, Instant endAt,
                      String impact);

    /** Deletes the delivery log older than 30 days. */
    int purgeOldDeliveries();
}
