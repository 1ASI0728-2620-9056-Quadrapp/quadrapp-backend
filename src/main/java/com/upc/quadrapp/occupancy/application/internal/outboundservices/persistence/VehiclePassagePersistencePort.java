package com.upc.quadrapp.occupancy.application.internal.outboundservices.persistence;

import java.util.List;
import java.util.Optional;
import java.time.Instant;

public interface VehiclePassagePersistencePort {

    /** Records the passage once per event ID; returns false if it was already recorded. */
    boolean appendIfAbsent(String eventId, Long tenantId, Long parkingLotId, Long accessPointId, boolean entering,
                           Instant passedAt, Instant recordedAt);

    /** Passages since the moment through the accesses that count flow; empty when none counts it. */
    Optional<Flow> flowSince(Long parkingLotId, Instant since);

    record Flow(long entries, long exits) {}

    /**
     * The same passages as {@link #flowSince}, one item per access that counts flow (zero counts
     * included), ordered by access ID; empty when none counts it. The items add up to its totals.
     */
    List<AccessFlow> flowByAccessSince(Long parkingLotId, Instant since);

    record AccessFlow(Long accessPointId, long entries, long exits) {}

    int deletePassedBefore(Instant cutoff);
}
