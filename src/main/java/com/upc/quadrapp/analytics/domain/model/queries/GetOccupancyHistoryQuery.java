package com.upc.quadrapp.analytics.domain.model.queries;

import com.upc.quadrapp.analytics.domain.model.valueobjects.AnalysisPeriod;
import com.upc.quadrapp.analytics.domain.model.valueobjects.Granularity;

import java.util.Objects;

/** {@code zoneId} is optional: null analyses the whole parking lot (US21, scenario 2). */
public record GetOccupancyHistoryQuery(Long parkingLotId, Long zoneId, AnalysisPeriod period, Granularity granularity) {
    public GetOccupancyHistoryQuery {
        Objects.requireNonNull(parkingLotId, "parkingLotId is required.");
        Objects.requireNonNull(period, "The period is required.");
        Objects.requireNonNull(granularity, "granularity is required.");
    }
}
