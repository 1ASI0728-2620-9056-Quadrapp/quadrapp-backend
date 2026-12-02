package com.upc.quadrapp.prediction.domain.model.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A forecast run expects the parking lot to reach its saturation threshold within the next hour.
 * {@code saturationExpectedAt} is the earliest moment of the run; {@code expectedOccupancyPct}
 * the highest occupancy the run expects.
 */
public record SaturationForecasted(
        Long tenantId,
        Long parkingLotId,
        UUID runId,
        Instant saturationExpectedAt,
        BigDecimal expectedOccupancyPct,
        int saturationThresholdPct,
        Instant generatedAt
) {
}
