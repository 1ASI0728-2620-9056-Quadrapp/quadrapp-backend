package com.upc.quadrapp.prediction.domain.model.events;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * An arrival advice of category LOW was just issued to a user (US23, scenario 2). Only the ETA
 * in minutes travels, never a location.
 */
public record LowArrivalAdviceIssued(
        Long tenantId,
        Long userId,
        Long parkingLotId,
        int etaMinutes,
        BigDecimal probabilityOfSpace,
        Instant generatedAt
) {
}
