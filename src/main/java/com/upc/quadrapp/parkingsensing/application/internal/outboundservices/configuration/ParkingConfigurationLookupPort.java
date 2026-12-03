package com.upc.quadrapp.parkingsensing.application.internal.outboundservices.configuration;

import java.util.Map;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.SensorState;

public interface ParkingConfigurationLookupPort {
    void requireParkingLot(Long institutionId, Long parkingLotId);
    void requireSpace(Long institutionId, Long parkingLotId, Long spaceId);
    void requireAccess(Long institutionId, Long parkingLotId, Long accessId);
    int lowBatteryThresholdPct(Long parkingLotId);
    /** Institution that owns the parking lot; IllegalArgumentException if it does not exist. */
    Long institutionOf(Long parkingLotId);
    Map<Long, String> spaceLabelsOf(Long parkingLotId);
    int minimumDetectionSeconds(Long institutionId, Long parkingLotId, SensorState state);
}
