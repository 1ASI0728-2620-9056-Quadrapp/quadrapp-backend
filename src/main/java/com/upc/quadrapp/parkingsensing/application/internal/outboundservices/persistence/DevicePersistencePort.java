package com.upc.quadrapp.parkingsensing.application.internal.outboundservices.persistence;

import java.time.Duration;
import java.time.Instant;
import com.upc.quadrapp.parkingsensing.domain.model.aggregates.Device;
import java.util.List;
import java.util.Optional;

public interface DevicePersistencePort {
    Device save(Device device);
    Optional<Device> findById(Long id);
    Optional<Device> findByHardwareId(String hardwareId);
    List<Device> findByInstitutionIdAndParkingLotId(Long institutionId, Long parkingLotId);
    boolean existsByHardwareId(String hardwareId);
    List<Device> findByGatewayId(Long gatewayId);
    void updateApiKeyHash(Long deviceId, String apiKeyHash);
    /** Devices in service whose last report (or registration) is older than their interval plus the grace. */
    List<Device> findSilentSince(Instant now, Duration grace);
    /** Marks the device unless it reported meanwhile; returns whether it did. */
    boolean markUnreachable(Device device, Instant now);
    Optional<Instant> lastReportOf(Long parkingLotId);
    List<Device> findAll();
    boolean existsAssignedSpaceExcludingDevice(Long spaceId, Long excludedDeviceId);
}