package com.upc.quadrapp.analytics.domain.model.valueobjects;

import java.math.BigDecimal;

/**
 * Accuracy of one model version and horizon (US34): the mean absolute error in percentage
 * points and the share of forecasts whose error stayed within the parking lot's margin.
 */
public record ModelAccuracy(
        String modelVersion,
        int horizonMinutes,
        long evaluatedForecasts,
        BigDecimal meanAbsoluteErrorPct,
        BigDecimal withinMarginPct
) {
}
