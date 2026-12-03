package com.upc.quadrapp.parkingconfiguration.application.internal.outboundservices.persistence;

import com.upc.quadrapp.parkingconfiguration.domain.model.entities.Space;

import java.util.List;
import java.util.Optional;

public interface SpacePersistencePort {

    Space save(Space value);

    Optional<Space> findById(Long id);

    /**
     * Stores only the label, type and active flag of an existing space, leaving its occupancy
     * state untouched so a concurrent sensor detection is never overwritten, and returns the space
     * as stored afterwards.
     */
    Space updateDefinition(Space value);

    Optional<Space> findByIdForOccupancyUpdate(Long id);

    List<Space> findByLevelId(Long levelId);

    boolean existsByLevelIdAndLabel(
            Long levelId,
            String label
    );
}
