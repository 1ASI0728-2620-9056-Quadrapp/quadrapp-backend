package com.upc.quadrapp.analytics.application.internal.commandservices;

import com.upc.quadrapp.analytics.domain.model.valueobjects.AccuracyReport;
import com.upc.quadrapp.analytics.domain.model.valueobjects.AnalysisPeriod;
import com.upc.quadrapp.analytics.domain.model.valueobjects.OccupancyHistory;

import java.math.BigDecimal;

/**
 * Writes an analytics report as CSV: a short header, then one block per section that starts with
 * the section name on its own line and is separated from the next by an empty line.
 */
final class AnalyticsReportCsv {

    static final String NO_ALERT_HISTORY = "No alert history is available yet.";

    private final StringBuilder csv = new StringBuilder();

    AnalyticsReportCsv(Long parkingLotId, AnalysisPeriod period) {
        row("Quadrapp analytics report");
        row("parkingLotId", parkingLotId);
        row("from", period.from());
        row("to", period.to());
    }

    AnalyticsReportCsv occupancy(OccupancyHistory history) {
        section("OCCUPANCY");
        row("timeZone", history.timeZone());
        row("granularity", history.granularity());
        row("start", "averageOccupancyPct", "peakOccupancyPct", "samples");
        history.buckets().forEach(bucket -> row(bucket.start(), bucket.averageOccupancyPct(),
                bucket.peakOccupancyPct(), bucket.samples()));
        return this;
    }

    AnalyticsReportCsv accuracy(AccuracyReport report) {
        section("ACCURACY");
        row("accuracyMarginPct", report.accuracyMarginPct());
        row("modelVersion", "horizonMinutes", "evaluatedForecasts", "meanAbsoluteErrorPct", "withinMarginPct");
        report.models().forEach(model -> row(model.modelVersion(), model.horizonMinutes(),
                model.evaluatedForecasts(), model.meanAbsoluteErrorPct(), model.withinMarginPct()));
        return this;
    }

    /** Analytics has no alert history to read yet, so the block only says so. */
    AnalyticsReportCsv alerts() {
        section("ALERTS");
        row(NO_ALERT_HISTORY);
        return this;
    }

    String content() {
        return csv.toString();
    }

    private void section(String name) {
        csv.append("\r\n");
        row(name);
    }

    private void row(Object... values) {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                csv.append(',');
            }
            csv.append(escape(values[i]));
        }
        csv.append("\r\n");
    }

    private static String escape(Object value) {
        if (value == null) {
            return "";
        }
        String text = value instanceof BigDecimal number ? number.toPlainString() : value.toString();
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }
}
