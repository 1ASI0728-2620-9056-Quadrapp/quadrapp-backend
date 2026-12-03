package com.upc.quadrapp.analytics.domain.model.valueobjects;

import java.time.ZoneId;
import java.util.List;

/**
 * Recurring demand: the average occupancy of every weekday-hour slot of the period that had data,
 * ordered by weekday and hour. Unlike the peak hours, no minimum of days is required: each slot
 * says on how many days it had data.
 */
public record DemandPatterns(
        Long parkingLotId,
        Long zoneId,
        AnalysisPeriod period,
        ZoneId timeZone,
        int daysWithData,
        List<HourlySlot> patterns
) {
    public DemandPatterns {
        patterns = List.copyOf(patterns);
    }
}
