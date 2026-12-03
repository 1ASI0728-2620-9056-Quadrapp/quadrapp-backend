package com.upc.quadrapp.parkingconfiguration.domain.model.commands;

import java.math.BigDecimal;
import java.time.LocalTime;

/**
 * Partial update of a parking lot, its data and its operating settings. A {@code null} field
 * keeps its current value.
 */
public record UpdateParkingLotCommand(Long parkingLotId, String name, String address,
        BigDecimal latitude, BigDecimal longitude, LocalTime opensAt, LocalTime closesAt, Integer saturationThresholdPct,
        Integer lowBatteryThresholdPct, Integer staleAfterSeconds, Integer flowWindowMinutes, Integer accuracyMarginPct,
        Integer occupiedDebounceS, Integer freedDebounceS, Integer lowAvailabilityPct)
{
    public UpdateParkingLotCommand {
        if (parkingLotId == null || parkingLotId <= 0) {
            throw new IllegalArgumentException("parkingLotId must be positive.");
        }
    }
}
