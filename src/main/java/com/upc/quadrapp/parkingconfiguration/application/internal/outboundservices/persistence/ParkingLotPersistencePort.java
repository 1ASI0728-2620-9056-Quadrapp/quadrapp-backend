package com.upc.quadrapp.parkingconfiguration.application.internal.outboundservices.persistence;

import com.upc.quadrapp.parkingconfiguration.domain.model.aggregates.ParkingLot;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ParkingLotPersistencePort {

    ParkingLot save(ParkingLot value);

    Optional<ParkingLot> findById(Long id);

    List<ParkingLot> findByInstitutionId(Long institutionId);

    /** Every parking lot of the platform. */
    List<ParkingLot> findAll();

    /** IDs of the parking lots in service, of every institution. */
    List<Long> findActiveIds();

    /**
     * Advances the layout version of the lot by one in a single atomic update, so concurrent
     * publications never reuse a version, and returns the lot as stored afterwards.
     */
    ParkingLot publishLayout(Long id, Instant publishedAt);

    /**
     * Advances the layout version of the lot by one only while it still equals
     * {@code baseVersion}, checked in the same atomic update, so two publications from the same
     * base never both succeed. Throws {@code LayoutVersionConflictException} and changes nothing
     * when the base is no longer current.
     */
    ParkingLot publishLayout(Long id, int baseVersion, Instant publishedAt);

    boolean existsByInstitutionIdAndName(
            Long institutionId,
            String name
    );
}
