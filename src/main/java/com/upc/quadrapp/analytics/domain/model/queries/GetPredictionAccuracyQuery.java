package com.upc.quadrapp.analytics.domain.model.queries;

import com.upc.quadrapp.analytics.domain.model.valueobjects.AnalysisPeriod;

import java.util.Objects;

public record GetPredictionAccuracyQuery(Long parkingLotId, AnalysisPeriod period) {
    public GetPredictionAccuracyQuery {
        Objects.requireNonNull(parkingLotId, "parkingLotId is required.");
        Objects.requireNonNull(period, "The period is required.");
    }
}
