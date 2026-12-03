package com.upc.quadrapp.analytics.domain.model.commands;

import com.upc.quadrapp.analytics.domain.model.valueobjects.AnalysisPeriod;
import com.upc.quadrapp.analytics.domain.model.valueobjects.ReportFormat;
import com.upc.quadrapp.analytics.domain.model.valueobjects.ReportSection;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Export the analytics of a parking lot over a period as a report sent by email to the requester.
 * The sections are kept in the order of {@link ReportSection}, without repetitions.
 */
public record ExportAnalyticsReportCommand(
        Long parkingLotId,
        AnalysisPeriod period,
        Set<ReportSection> sections,
        ReportFormat format
) {
    public ExportAnalyticsReportCommand {
        if (parkingLotId == null) {
            throw new IllegalArgumentException("parkingLotId is required.");
        }
        if (period == null) {
            throw new IllegalArgumentException("from and to are required.");
        }
        if (format == null) {
            throw new IllegalArgumentException("format is required.");
        }
        sections = Collections.unmodifiableSet(EnumSet.copyOf(requireSections(sections)));
    }

    private static Set<ReportSection> requireSections(Set<ReportSection> sections) {
        if (sections == null || sections.isEmpty() || sections.stream().anyMatch(section -> section == null)) {
            throw new IllegalArgumentException("sections must not be empty.");
        }
        return sections;
    }
}
