package com.upc.quadrapp.analytics.interfaces.rest.resources;

import com.upc.quadrapp.analytics.domain.model.valueobjects.AccuracyReport;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AccuracyReportResource(
        Long parkingLotId,
        Instant from,
        Instant to,
        int accuracyMarginPct,
        boolean computable,
        List<Model> models
) {
    public record Model(String modelVersion, int horizonMinutes, long evaluatedForecasts,
                        BigDecimal meanAbsoluteErrorPct, BigDecimal withinMarginPct) {}

    public static AccuracyReportResource from(AccuracyReport report) {
        return new AccuracyReportResource(
                report.parkingLotId(),
                report.period().from(),
                report.period().to(),
                report.accuracyMarginPct(),
                report.computable(),
                report.models().stream()
                        .map(m -> new Model(m.modelVersion(), m.horizonMinutes(), m.evaluatedForecasts(),
                                m.meanAbsoluteErrorPct(), m.withinMarginPct()))
                        .toList()
        );
    }
}
