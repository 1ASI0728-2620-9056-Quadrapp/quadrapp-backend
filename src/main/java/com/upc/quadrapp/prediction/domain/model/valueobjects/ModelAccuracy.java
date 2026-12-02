package com.upc.quadrapp.prediction.domain.model.valueobjects;

import java.math.BigDecimal;

/**
 * Accuracy of the evaluated forecasts of one model version and horizon in a period (US34, TS11):
 * the mean absolute error in percentage points and the share of forecasts whose error stayed
 * within the parking lot's accuracy margin.
 */
public record ModelAccuracy(
        String modelVersion,
        int horizonMinutes,
        long evaluatedForecasts,
        BigDecimal meanAbsoluteErrorPct,
        BigDecimal withinMarginPct
) {
}
