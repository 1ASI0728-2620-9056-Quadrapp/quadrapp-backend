package com.upc.quadrapp.occupancy.interfaces.acl;

import com.upc.quadrapp.occupancy.application.internal.outboundservices.persistence.VehiclePassagePersistencePort;
import com.upc.quadrapp.occupancy.application.internal.outboundservices.persistence.OccupancyHistoryPersistencePort;
import com.upc.quadrapp.occupancy.application.internal.queryservices.OccupancyHistoryQueryService;
import com.upc.quadrapp.occupancy.domain.model.aggregates.OccupancySnapshot;
import com.upc.quadrapp.occupancy.domain.model.commands.CreateParkingLotSnapshotCommand;
import com.upc.quadrapp.occupancy.domain.model.valueobjects.OccupancySummary;
import com.upc.quadrapp.occupancy.domain.services.OccupancyCommandService;
import com.upc.quadrapp.occupancy.domain.services.OccupancyQueryService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@Component
public class OccupancyContextFacade {

    private final OccupancyCommandService commands;
    private final OccupancyQueryService queries;
    private final OccupancyHistoryQueryService history;
    private final VehiclePassagePersistencePort passages;

    public OccupancyContextFacade(
            OccupancyCommandService commands,
            OccupancyQueryService queries,
            OccupancyHistoryQueryService history,
            VehiclePassagePersistencePort passages
    ) {
        this.commands = commands;
        this.queries = queries;
        this.history = history;
        this.passages = passages;
    }

    public OccupancyView occupancyByParkingLot(Long parkingLotId) {
        return OccupancyView.from(queries.getByParkingLot(parkingLotId));
    }

    public OccupancyView occupancyByZone(Long zoneId) {
        return OccupancyView.from(queries.getByZone(zoneId));
    }

    public OccupancyView occupancyByLevel(Long levelId) {
        return OccupancyView.from(queries.getByLevel(levelId));
    }

    public List<OccupancySnapshotView> snapshotsByZone(
            Long zoneId,
            Instant from,
            Instant to
    ) {
        return queries.getSnapshots(zoneId, from, to)
                .stream()
                .map(OccupancySnapshotView::from)
                .toList();
    }

    public List<OccupancySnapshotView> captureSnapshotsByParkingLot(Long parkingLotId) {
        return commands.handle(new CreateParkingLotSnapshotCommand(parkingLotId))
                .stream()
                .map(OccupancySnapshotView::from)
                .toList();
    }

    public List<OccupancySnapshotView> snapshotsByParkingLot(
            Long parkingLotId,
            Instant from,
            Instant to
    ) {
        return queries.getSnapshotsByParkingLot(parkingLotId, from, to)
                .stream()
                .map(OccupancySnapshotView::from)
                .toList();
    }

    public OccupancyView currentOccupancyForInternalUse(Long parkingLotId) {
        return OccupancyView.from(queries.getByParkingLotForInternalUse(parkingLotId));
    }

    /**
     * Entries and exits since the moment; empty when no access of the lot counts flow. Internal read:
     * the caller checks access to the parking lot.
     */
    public Optional<FlowView> flowSince(Long parkingLotId, Instant since) {
        return passages.flowSince(parkingLotId, since).map(flow -> new FlowView(flow.entries(), flow.exits()));
    }

    public record FlowView(long entries, long exits) {}

    /**
     * The flow of {@link #flowSince} split by access: one item per access that counts flow (zero
     * counts included), ordered by access ID; empty when none counts it. Internal read: the caller
     * checks access to the parking lot.
     */
    public List<AccessFlowView> flowByAccessSince(Long parkingLotId, Instant since) {
        return passages.flowByAccessSince(parkingLotId, since).stream()
                .map(flow -> new AccessFlowView(flow.accessPointId(), flow.entries(), flow.exits()))
                .toList();
    }

    public record AccessFlowView(Long accessId, long entries, long exits) {}

    /**
     * Lot totals of the minute snapshot closest to {@code at} within {@code ±tolerance}; empty
     * when there is none. Internal read for system jobs (it does not check the caller).
     */
    public Optional<OccupancyView> lotOccupancyAt(Long parkingLotId, Instant at, Duration tolerance) {
        return history.lotOccupancyAt(parkingLotId, at, tolerance).map(OccupancyView::from);
    }

    /**
     * Average occupancy (occupied / known spaces, in %) of the slot {@code [slotStart, +slotLength)}
     * on the same weekday of each of the past {@code weeks} weeks (1 to 8), with the number of
     * weeks that had data. Internal read for system jobs (it does not check the caller).
     */
    public WeeklySlotAverageView weeklySlotAverage(
            Long parkingLotId,
            Instant slotStart,
            Duration slotLength,
            int weeks
    ) {
        var average = history.weeklySlotAverage(parkingLotId, slotStart, slotLength, weeks);
        return new WeeklySlotAverageView(average.weeksWithData(), average.averageOccupancyPct());
    }

    /**
     * Occupancy history aggregated per {@code HOUR} or {@code DAY} of {@code timeZone} for the
     * parking lot, or for one of its zones when {@code zoneId} is not null. Internal read: the
     * caller checks access to the parking lot. Snapshots are kept 8 weeks.
     */
    public List<OccupancyBucketView> occupancyHistory(
            Long parkingLotId,
            Long zoneId,
            Instant from,
            Instant to,
            String granularity,
            ZoneId timeZone
    ) {
        var unit = OccupancyHistoryPersistencePort.BucketUnit.valueOf(granularity);
        return history.occupancyBuckets(parkingLotId, zoneId, from, to, unit, timeZone)
                .stream()
                .map(bucket -> new OccupancyBucketView(bucket.start(), bucket.averageOccupancyPct(),
                        bucket.peakOccupancyPct(), bucket.samples()))
                .toList();
    }

    public record OccupancyBucketView(LocalDateTime start, BigDecimal averageOccupancyPct,
                                      BigDecimal peakOccupancyPct, long samples) {}

    /** {@code averageOccupancyPct} is null when no week has data. */
    public record WeeklySlotAverageView(int weeksWithData, BigDecimal averageOccupancyPct) {}

    public record OccupancyView(
            String scopeType,
            Long scopeId,
            Instant takenAt,
            long totalSpaces,
            long freeCount,
            long occupiedCount,
            long unknownCount
    ) {
        private static OccupancyView from(OccupancySummary summary) {
            return new OccupancyView(
                    summary.scopeType().name(),
                    summary.scopeId(),
                    summary.takenAt(),
                    summary.counts().totalSpaces(),
                    summary.counts().freeCount(),
                    summary.counts().occupiedCount(),
                    summary.counts().unknownCount()
            );
        }
    }

    public record OccupancySnapshotView(
            Long id,
            Long zoneId,
            Instant takenAt,
            long totalSpaces,
            long freeCount,
            long occupiedCount,
            long unknownCount
    ) {
        private static OccupancySnapshotView from(OccupancySnapshot snapshot) {
            return new OccupancySnapshotView(
                    snapshot.id(),
                    snapshot.zoneId(),
                    snapshot.takenAt(),
                    snapshot.counts().totalSpaces(),
                    snapshot.counts().freeCount(),
                    snapshot.counts().occupiedCount(),
                    snapshot.counts().unknownCount()
            );
        }
    }
}
