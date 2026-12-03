package com.upc.quadrapp.parkingsensing.application.internal.commandservices;

import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.GatewayKey;
import org.springframework.transaction.support.TransactionOperations;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.authorization.ParkingSensingAuthorizationPort;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.configuration.ParkingConfigurationLookupPort;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.persistence.DevicePersistencePort;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.readings.SensorFeedStatePort;

import com.upc.quadrapp.parkingsensing.domain.model.aggregates.Device;
import com.upc.quadrapp.parkingsensing.domain.model.commands.*;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.DeviceStatus;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.DeviceType;
import com.upc.quadrapp.parkingsensing.domain.services.DeviceCommandService;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

public final class DeviceCommandServiceImpl implements DeviceCommandService {

    private final DevicePersistencePort devices;
    private final ParkingConfigurationLookupPort configuration;
    private final ParkingSensingAuthorizationPort authorization;
    private final SensorFeedStatePort feeds;
    private final TransactionOperations transactions;
    private final Clock clock;

    public DeviceCommandServiceImpl(
            DevicePersistencePort devices,
            ParkingConfigurationLookupPort configuration,
            ParkingSensingAuthorizationPort authorization,
            SensorFeedStatePort feeds,
            TransactionOperations transactions,
            Clock clock
    ) {
        this.devices = Objects.requireNonNull(devices);
        this.configuration = Objects.requireNonNull(configuration);
        this.authorization = Objects.requireNonNull(authorization);
        this.feeds = Objects.requireNonNull(feeds);
        this.transactions = Objects.requireNonNull(transactions);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public Device handle(RegisterDeviceCommand command) {
        authorization.requireInstitutionWrite(
                command.institutionId()
        );

        configuration.requireParkingLot(
                command.institutionId(),
                command.parkingLotId()
        );

        if (command.gatewayId() != null) {
            Device gateway = requireDevice(command.gatewayId());

            authorization.requireInstitutionWrite(
                    gateway.getInstitutionId()
            );

            if (gateway.getType() != DeviceType.GATEWAY ||
                    gateway.getStatus() == DeviceStatus.DECOMMISSIONED ||
                    !gateway.getParkingLotId().equals(
                            command.parkingLotId()
                    )) {
                throw new IllegalArgumentException(
                        "Gateway must be active and belong to the same parking lot."
                );
            }
        }

        if (devices.existsByHardwareId(command.hardwareId())) {
            throw new IllegalStateException(
                    "Hardware identifier is already registered."
            );
        }

        Device device = Device.register(
                command.institutionId(),
                command.parkingLotId(),
                command.hardwareId(),
                command.type(),
                command.reportIntervalSeconds(),
                command.gatewayId(),
                command.directional(),
                command.firmwareVersion(),
                command.registeredBy(),
                Instant.now(clock)
        );

        return devices.save(device);
    }

    @Override
    public Device handle(AssignDeviceCommand command) {
        Device device = requireDevice(command.deviceId());

        authorization.requireInstitutionWrite(
                device.getInstitutionId()
        );

        if (command.spaceId() != null) {
            configuration.requireSpace(
                    device.getInstitutionId(),
                    device.getParkingLotId(),
                    command.spaceId()
            );

            if (devices.existsAssignedSpaceExcludingDevice(
                    command.spaceId(),
                    device.getId()
            )) {
                throw new IllegalStateException(
                        "Parking space already has an assigned sensor."
                );
            }

            boolean changed = !command.spaceId().equals(
                    device.getSpaceId()
            );

            device.assignToSpace(command.spaceId());

            Device saved = devices.save(device);

            if (changed) {
                feeds.reset(saved.getId());
            }

            return saved;
        }

        configuration.requireAccess(
                device.getInstitutionId(),
                device.getParkingLotId(),
                command.accessId()
        );

        boolean changed = !command.accessId().equals(
                device.getAccessId()
        );

        device.assignToAccess(command.accessId());

        Device saved = devices.save(device);

        if (changed) {
            feeds.reset(saved.getId());
        }

        return saved;
    }

    @Override
    public Device handle(DecommissionDeviceCommand command) {
        Device device = requireDevice(command.deviceId());

        authorization.requireInstitutionWrite(
                device.getInstitutionId()
        );

        device.decommission();

        Device saved = devices.save(device);

        feeds.deactivate(saved.getId());

        return saved;
    }

    @Override
    public Device handle(ReplaceDeviceCommand command) {
        Device current = requireDevice(command.deviceId());

        authorization.requireInstitutionWrite(
                current.getInstitutionId()
        );

        if (devices.existsByHardwareId(command.hardwareId().trim())) {
            throw new IllegalStateException(
                    "Hardware identifier is already registered."
            );
        }

        Device saved = transactions.execute(status -> replace(current, command));

        feeds.deactivate(current.getId());

        return saved;
    }

    private Device replace(Device current, ReplaceDeviceCommand command) {
        Long spaceId = current.getSpaceId();
        Long accessId = current.getAccessId();

        Device replacement = devices.save(current.replacement(
                command.hardwareId(),
                command.firmwareVersion(),
                command.actorId(),
                Instant.now(clock)
        ));

        // The current device is released first: a space has at most one sensor.
        current.replaceWith(replacement.getId());
        devices.save(current);

        if (spaceId != null) {
            replacement.assignToSpace(spaceId);
        } else if (accessId != null) {
            replacement.assignToAccess(accessId);
        }

        if (current.getType() == DeviceType.GATEWAY) {
            devices.findByGatewayId(current.getId()).stream()
                    .filter(sensor -> sensor.getStatus() != DeviceStatus.DECOMMISSIONED)
                    .forEach(sensor -> {
                        sensor.linkToGateway(replacement.getId());
                        devices.save(sensor);
                    });
        }

        return devices.save(replacement);
    }

    @Override
    public GatewayKey handle(IssueGatewayKeyCommand command) {
        Device device = requireDevice(command.deviceId());

        authorization.requireInstitutionWrite(
                device.getInstitutionId()
        );

        if (device.getType() != DeviceType.GATEWAY ||
                device.getStatus() == DeviceStatus.DECOMMISSIONED) {
            throw new IllegalStateException(
                    "Only an active gateway can have a key."
            );
        }

        GatewayKey key = GatewayKey.generate();
        devices.updateApiKeyHash(device.getId(), key.hash());

        return key;
    }

    private Device requireDevice(Long id) {
        return devices.findById(id)
                .orElseThrow(
                        () -> new IllegalArgumentException(
                                "Device not found."
                        )
                );
    }
}
