
package com.upc.quadrapp.parkingconfiguration.interfaces.acl;

import java.util.HashMap;
import java.util.Map;
import com.upc.quadrapp.parkingconfiguration.application.internal.outboundservices.persistence.*;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ParkingSensingConfigurationFacade {

    private final ParkingLotPersistencePort lots;
    private final ZonePersistencePort zones;
    private final LevelPersistencePort levels;
    private final SpacePersistencePort spaces;
    private final AccessPersistencePort accesses;

    public void requireParkingLot(
            Long institutionId,
            Long parkingLotId
    ) {
        var lot = lots.findById(parkingLotId)
                .orElseThrow(
                        () -> new IllegalArgumentException(
                                "Parking lot not found."
                        )
                );

        if (!lot.getInstitutionId().equals(institutionId)) {
            throw new AccessDeniedException(
                    "Parking lot belongs to another institution."
            );
        }
    }

    public void requireSpace(
            Long institutionId,
            Long parkingLotId,
            Long spaceId
    ) {
        requireParkingLot(institutionId, parkingLotId);

        var space = spaces.findById(spaceId)
                .orElseThrow(
                        () -> new IllegalArgumentException(
                                "Space not found."
                        )
                );

        var level = levels.findById(space.getLevelId())
                .orElseThrow(
                        () -> new IllegalStateException(
                                "Space level not found."
                        )
                );

        var zone = zones.findById(level.getZoneId())
                .orElseThrow(
                        () -> new IllegalStateException(
                                "Level zone not found."
                        )
                );

        if (!zone.getParkingLotId().equals(parkingLotId)) {
            throw new AccessDeniedException(
                    "Space does not belong to this parking lot."
            );
        }
    }

    public void requireAccess(
            Long institutionId,
            Long parkingLotId,
            Long accessId
    ) {
        requireParkingLot(institutionId, parkingLotId);

        var access = accesses.findById(accessId)
                .orElseThrow(
                        () -> new IllegalArgumentException(
                                "Access not found."
                        )
                );

        if (!access.getParkingLotId().equals(parkingLotId)) {
            throw new AccessDeniedException(
                    "Access does not belong to this parking lot."
            );
        }
    }

    public int lowBatteryThresholdPct(Long parkingLotId) {
        return lots.findById(parkingLotId)
                .orElseThrow(() -> new IllegalArgumentException("Parking lot not found."))
                .getLowBatteryThresholdPct();
    }

    public Long institutionOf(Long parkingLotId) {
        return lots.findById(parkingLotId)
                .orElseThrow(() -> new IllegalArgumentException("Parking lot not found."))
                .getInstitutionId();
    }

    /** Label of every space of the parking lot, by space ID. Internal read: it does not check the caller. */
    public Map<Long, String> spaceLabelsOf(Long parkingLotId) {
        Map<Long, String> labels = new HashMap<>();
        zones.findByParkingLotId(parkingLotId).forEach(zone ->
                levels.findByZoneId(zone.getId()).forEach(level ->
                        spaces.findByLevelId(level.getId()).forEach(space ->
                                labels.put(space.getId(), space.getLabel()))));
        return labels;
    }

    public int detectionSeconds(
            Long institutionId,
            Long parkingLotId,
            boolean occupied
    ) {
        requireParkingLot(institutionId, parkingLotId);

        var lot = lots.findById(parkingLotId)
                .orElseThrow(
                        () -> new IllegalArgumentException(
                                "Parking lot not found."
                        )
                );

        return occupied
                ? lot.getOccupiedDebounceS()
                : lot.getFreedDebounceS();
    }
}
