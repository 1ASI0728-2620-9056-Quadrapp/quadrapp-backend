package com.upc.quadrapp.analytics.interfaces.rest.resources;

import com.upc.quadrapp.analytics.domain.model.valueobjects.OccupancyHistory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/** {@code start} of each bucket is a local time of {@code timeZone}. */
public record OccupancyHistoryResource(
        Long parkingLotId,
        Long zoneId,
        Instant from,
        Instant to,
        String granularity,
        String timeZone,
        boolean hasData,
        List<Bucket> buckets
) {
    public record Bucket(LocalDateTime start, BigDecimal averageOccupancyPct, BigDecimal peakOccupancyPct, long samples) {}

    public static OccupancyHistoryResource from(OccupancyHistory history) {
        return new OccupancyHistoryResource(
                history.parkingLotId(),
                history.zoneId(),
                history.period().from(),
                history.period().to(),
                history.granularity().name(),
                history.timeZone().getId(),
                history.hasData(),
                history.buckets().stream()
                        .map(b -> new Bucket(b.start(), b.averageOccupancyPct(), b.peakOccupancyPct(), b.samples()))
                        .toList()
        );
    }
}
