package com.upc.quadrapp.analytics.domain.model.valueobjects;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Occupancy of one hour or day. {@code start} is a local time of the analytics time zone.
 * Occupancy is occupied / known spaces, so unknown spaces never count; {@code samples} is the
 * number of minute snapshots aggregated.
 */
public record OccupancyBucket(
        LocalDateTime start,
        BigDecimal averageOccupancyPct,
        BigDecimal peakOccupancyPct,
        long samples
) {
}
