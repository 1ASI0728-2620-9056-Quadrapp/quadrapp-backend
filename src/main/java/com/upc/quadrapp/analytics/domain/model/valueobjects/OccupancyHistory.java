package com.upc.quadrapp.analytics.domain.model.valueobjects;

import java.time.ZoneId;
import java.util.List;

/** Occupancy history of a parking lot, or of one zone when {@code zoneId} is not null (US21). */
public record OccupancyHistory(
        Long parkingLotId,
        Long zoneId,
        AnalysisPeriod period,
        Granularity granularity,
        ZoneId timeZone,
        List<OccupancyBucket> buckets
) {
    public OccupancyHistory {
        buckets = List.copyOf(buckets);
    }

    /** False when the period has no record (US21, scenario 3). */
    public boolean hasData() {
        return !buckets.isEmpty();
    }
}
