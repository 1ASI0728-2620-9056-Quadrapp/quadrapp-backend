package com.upc.quadrapp.parkingsensing.application.internal.queryservices;

import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.DeviceHealthReport;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.DeviceStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.authorization.ParkingSensingAuthorizationPort;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.configuration.ParkingConfigurationLookupPort;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.persistence.DevicePersistencePort;
import com.upc.quadrapp.parkingsensing.domain.model.aggregates.Device;
import com.upc.quadrapp.parkingsensing.domain.model.queries.*;
import com.upc.quadrapp.parkingsensing.domain.services.DeviceQueryService;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class DeviceQueryServiceImpl implements DeviceQueryService {
    private final DevicePersistencePort devices;
    private final ParkingConfigurationLookupPort configuration;
    private final ParkingSensingAuthorizationPort authorization;
    private final Clock clock;
    private final Duration grace;

    public DeviceQueryServiceImpl(DevicePersistencePort devices,
                                  ParkingConfigurationLookupPort configuration,
                                  ParkingSensingAuthorizationPort authorization,
                                  Clock clock, Duration grace) {
        this.devices = Objects.requireNonNull(devices);
        this.configuration = Objects.requireNonNull(configuration);
        this.authorization = Objects.requireNonNull(authorization);
        this.clock = Objects.requireNonNull(clock);
        this.grace = Objects.requireNonNull(grace);
    }

    @Override
    public Optional<Device> handle(GetDeviceByIdQuery query) {
        Optional<Device> result = devices.findById(query.deviceId());
        result.ifPresent(device -> authorization.requireInstitutionRead(device.getInstitutionId()));
        return result;
    }

    @Override
    public Optional<Device> handle(GetDeviceByHardwareIdQuery query) {
        Optional<Device> result = devices.findByHardwareId(query.hardwareId());
        result.ifPresent(device -> authorization.requireInstitutionRead(device.getInstitutionId()));
        return result;
    }

    @Override
    public List<Device> handle(GetDevicesByParkingLotQuery query) {
        authorization.requireInstitutionRead(query.institutionId());
        configuration.requireParkingLot(query.institutionId(), query.parkingLotId());
        return devices.findByInstitutionIdAndParkingLotId(query.institutionId(), query.parkingLotId());
    }

    @Override
    public Long institutionOf(Long parkingLotId) {
        return configuration.institutionOf(parkingLotId);
    }

    @Override
    public DeviceHealthReport handle(GetDeviceHealthQuery query) {
        Long institutionId = configuration.institutionOf(query.parkingLotId());
        authorization.requireInstitutionStaff(institutionId);
        Instant now = clock.instant();
        Map<Long, String> labels = configuration.spaceLabelsOf(query.parkingLotId());
        return new DeviceHealthReport(now,
                devices.findByInstitutionIdAndParkingLotId(institutionId, query.parkingLotId()).stream()
                        .sorted(Comparator.comparing(Device::getId))
                        .map(device -> new DeviceHealthReport.Entry(
                                device,
                                device.isOverdue(now, grace) ? DeviceStatus.UNREACHABLE : device.getStatus(),
                                device.getSpaceId() == null ? null : labels.get(device.getSpaceId())))
                        .toList());
    }
}