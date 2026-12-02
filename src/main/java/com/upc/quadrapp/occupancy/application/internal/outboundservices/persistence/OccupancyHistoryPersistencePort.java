package com.upc.quadrapp.occupancy.application.internal.outboundservices.persistence;

import com.upc.quadrapp.occupancy.domain.model.valueobjects.OccupancyCounts;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/** Bounded reads of the per-minute snapshot history of a parking lot. */
public interface OccupancyHistoryPersistencePort {

    /** Lot totals (all zones) of the snapshot closest to {@code at} within {@code ±tolerance}. */
    Optional<LotSnapshot> findLotSnapshotClosestTo(Long parkingLotId, Instant at, Duration tolerance);

    /**
     * Average occupancy of the minutes in {@code [slotStart - k weeks, + slotLength)} for k = 1..weeks.
     * Minutes where no space is known are skipped.
     */
    WeeklySlotAverage weeklySlotAverage(Long parkingLotId, Instant slotStart, Duration slotLength, int weeks);

    /**
     * Occupancy of the parking lot (or of one zone when {@code zoneId} is not null) aggregated
     * per hour or per day of {@code timeZone}, for the snapshots in {@code [from, to)}. Each
     * minute counts occupied / known spaces; minutes with no known space are skipped.
     */
    List<OccupancyBucket> occupancyBuckets(Long parkingLotId, Long zoneId, Instant from, Instant to,
                                           BucketUnit unit, ZoneId timeZone);

    enum BucketUnit { HOUR, DAY }

    /** {@code start} is the local start of the bucket; percentages have two decimals. */
    record OccupancyBucket(LocalDateTime start, BigDecimal averageOccupancyPct,
                           BigDecimal peakOccupancyPct, long samples) {}

    record LotSnapshot(Instant takenAt, OccupancyCounts counts) {}

    /** {@code averageOccupancyPct} is null when no week has data. */
    record WeeklySlotAverage(int weeksWithData, BigDecimal averageOccupancyPct) {}
}
