package com.upc.quadrapp.analytics.interfaces.rest.resources;

import com.upc.quadrapp.analytics.domain.model.valueobjects.HourlySlot;
import com.upc.quadrapp.analytics.domain.model.valueobjects.PeakAnalysis;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** {@code hour} is a local hour (0-23) of {@code timeZone}. */
public record PeakAnalysisResource(
        Long parkingLotId,
        Instant from,
        Instant to,
        String timeZone,
        boolean sufficientData,
        int daysWithData,
        List<Slot> peaks,
        List<Slot> profile
) {
    public record Slot(String dayOfWeek, int hour, BigDecimal averageOccupancyPct, int daysWithData) {
        static Slot from(HourlySlot slot) {
            return new Slot(slot.dayOfWeek().name(), slot.hour(), slot.averageOccupancyPct(), slot.daysWithData());
        }
    }

    public static PeakAnalysisResource from(PeakAnalysis analysis) {
        return new PeakAnalysisResource(
                analysis.parkingLotId(),
                analysis.period().from(),
                analysis.period().to(),
                analysis.timeZone().getId(),
                analysis.sufficientData(),
                analysis.daysWithData(),
                analysis.peaks().stream().map(Slot::from).toList(),
                analysis.profile().stream().map(Slot::from).toList()
        );
    }
}
