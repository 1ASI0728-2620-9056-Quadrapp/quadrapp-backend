package com.upc.quadrapp.parkingsensing.interfaces.acl;

import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.persistence.DevicePersistencePort;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.DeviceStatus;
import java.time.Instant;
import com.upc.quadrapp.parkingsensing.domain.model.queries.GetDeviceByIdQuery;
import com.upc.quadrapp.parkingsensing.domain.model.queries.GetDevicesByParkingLotQuery;
import com.upc.quadrapp.parkingsensing.domain.services.DeviceQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ParkingSensingContextFacade {

    private final DeviceQueryService queries;
    private final DevicePersistencePort devices;

    /** When any device of the parking lot last reported. Internal read: it does not check the caller. */
    public Optional<Instant> lastReportOf(Long parkingLotId) {
        return devices.lastReportOf(parkingLotId);
    }

    /**
     * Devices in service of every institution. Internal read for the platform administration,
     * which checks the role of the caller itself.
     */
    public List<InventoryDeviceView> inventory() {
        return devices.findAll().stream()
                .filter(device -> device.getStatus() != DeviceStatus.DECOMMISSIONED)
                .map(device -> new InventoryDeviceView(device.getId(), device.getInstitutionId(),
                        device.getParkingLotId(), device.getHardwareId(), device.getType().name(),
                        device.getStatus().name(), device.getGatewayId(), device.getSpaceId(), device.getAccessId(),
                        device.getBatteryPct(), device.getFirmwareVersion(), device.getLastSeenAt(),
                        device.getRegisteredAt()))
                .toList();
    }

    public record InventoryDeviceView(Long id, Long institutionId, Long parkingLotId, String hardwareId, String type,
                                      String status, Long gatewayId, Long spaceId, Long accessId, Integer batteryPct,
                                      String firmwareVersion, Instant lastSeenAt, Instant registeredAt) {}

    public Optional<DeviceView> deviceOf(Long deviceId) {
        return queries.handle(new GetDeviceByIdQuery(deviceId))
                .map(device -> new DeviceView(
                        device.getId(),
                        device.getInstitutionId(),
                        device.getParkingLotId(),
                        device.getHardwareId(),
                        device.getType().name(),
                        device.getStatus().name(),
                        device.getSpaceId(),
                        device.getAccessId()
                ));
    }

    public List<DeviceView> devicesOf(Long institutionId, Long parkingLotId) {
        return queries.handle(new GetDevicesByParkingLotQuery(institutionId, parkingLotId))
                .stream()
                .map(device -> new DeviceView(
                        device.getId(),
                        device.getInstitutionId(),
                        device.getParkingLotId(),
                        device.getHardwareId(),
                        device.getType().name(),
                        device.getStatus().name(),
                        device.getSpaceId(),
                        device.getAccessId()
                ))
                .toList();
    }

    public record DeviceView(
            Long id,
            Long institutionId,
            Long parkingLotId,
            String hardwareId,
            String type,
            String status,
            Long spaceId,
            Long accessId
    ) {}
}