package com.upc.quadrapp.analytics.domain.model.valueobjects;

import java.util.List;

/**
 * Prediction accuracy of a period, per model version and horizon (US34, TS11 scenario 3). It is
 * not {@link #computable()} when no forecast of the period could be compared with the observed
 * occupancy (US34, scenario 3).
 */
public record AccuracyReport(
        Long parkingLotId,
        AnalysisPeriod period,
        int accuracyMarginPct,
        List<ModelAccuracy> models
) {
    public AccuracyReport {
        models = List.copyOf(models);
    }

    public boolean computable() {
        return models.stream().anyMatch(model -> model.evaluatedForecasts() > 0);
    }
}
