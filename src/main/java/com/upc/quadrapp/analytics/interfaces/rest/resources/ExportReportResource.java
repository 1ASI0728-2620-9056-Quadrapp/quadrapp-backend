package com.upc.quadrapp.analytics.interfaces.rest.resources;

import com.upc.quadrapp.analytics.domain.model.commands.ExportAnalyticsReportCommand;
import com.upc.quadrapp.analytics.domain.model.valueobjects.AnalysisPeriod;
import com.upc.quadrapp.analytics.domain.model.valueobjects.ReportFormat;
import com.upc.quadrapp.analytics.domain.model.valueobjects.ReportSection;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;

/** Body of a report export: the parking lot, the period [from, to), the sections and the format. */
public record ExportReportResource(
        Long parkingLotId,
        Instant from,
        Instant to,
        List<ReportSection> sections,
        ReportFormat format
) {
    public ExportAnalyticsReportCommand toCommand() {
        return new ExportAnalyticsReportCommand(parkingLotId, new AnalysisPeriod(from, to),
                sections == null ? null : new HashSet<>(sections), format);
    }
}
