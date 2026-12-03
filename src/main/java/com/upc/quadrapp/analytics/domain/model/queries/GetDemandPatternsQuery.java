package com.upc.quadrapp.analytics.domain.model.queries;

import com.upc.quadrapp.analytics.domain.model.valueobjects.AnalysisPeriod;

import java.util.Objects;

/** {@code zoneId} is optional: null analyses the whole parking lot. */
public record GetDemandPatternsQuery(Long parkingLotId, Long zoneId, AnalysisPeriod period) {
    public GetDemandPatternsQuery {
        Objects.requireNonNull(parkingLotId, "parkingLotId is required.");
        Objects.requireNonNull(period, "The period is required.");
    }
}
