package com.upc.quadrapp.analytics.domain.model.valueobjects;

import java.time.ZoneId;
import java.util.List;

/**
 * Periods of highest demand (US22). {@code peaks} are the busiest weekday-hour slots and
 * {@code profile} holds every slot with data, so days and hours can be compared (scenario 2).
 * Without {@code sufficientData} both lists are empty (scenario 3).
 */
public record PeakAnalysis(
        Long parkingLotId,
        AnalysisPeriod period,
        ZoneId timeZone,
        boolean sufficientData,
        int daysWithData,
        List<HourlySlot> peaks,
        List<HourlySlot> profile
) {
    public PeakAnalysis {
        peaks = List.copyOf(peaks);
        profile = List.copyOf(profile);
    }
}
