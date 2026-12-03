package com.upc.quadrapp.analytics.interfaces.rest.resources;

import com.upc.quadrapp.analytics.domain.model.valueobjects.DemandPatterns;
import com.upc.quadrapp.analytics.domain.model.valueobjects.HourlySlot;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** {@code hour} is a local hour (0-23) of {@code timeZone}; {@code zoneId} is null for the whole lot. */
public record DemandPatternsResource(
        Long parkingLotId,
        Long zoneId,
        Instant from,
        Instant to,
        String timeZone,
        int daysWithData,
        List<Pattern> patterns
) {
    public record Pattern(String dayOfWeek, int hour, BigDecimal averageOccupancyPct, int daysWithData) {
        static Pattern from(HourlySlot slot) {
            return new Pattern(slot.dayOfWeek().name(), slot.hour(), slot.averageOccupancyPct(), slot.daysWithData());
        }
    }

    public static DemandPatternsResource from(DemandPatterns demand) {
        return new DemandPatternsResource(
                demand.parkingLotId(),
                demand.zoneId(),
                demand.period().from(),
                demand.period().to(),
                demand.timeZone().getId(),
                demand.daysWithData(),
                demand.patterns().stream().map(Pattern::from).toList()
        );
    }
}
