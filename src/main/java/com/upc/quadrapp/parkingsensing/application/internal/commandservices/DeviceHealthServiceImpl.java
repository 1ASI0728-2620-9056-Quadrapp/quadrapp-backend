package com.upc.quadrapp.parkingsensing.application.internal.commandservices;

import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.events.SensingEventPublisherPort;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.persistence.DeviceIncidentPersistencePort;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.persistence.DevicePersistencePort;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.readings.SensorFeedStatePort;
import com.upc.quadrapp.parkingsensing.domain.model.aggregates.Device;
import com.upc.quadrapp.parkingsensing.domain.model.entities.DeviceIncident;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.DeviceStatus;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.DeviceType;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.IncidentType;
import com.upc.quadrapp.parkingsensing.domain.services.DeviceHealthService;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public final class DeviceHealthServiceImpl implements DeviceHealthService {

    private final DevicePersistencePort devices;
    private final DeviceIncidentPersistencePort incidents;
    private final SensorFeedStatePort feeds;
    private final SensingEventPublisherPort events;
    private final TransactionOperations transactions;
    private final Clock clock;
    private final Duration grace;

    public DeviceHealthServiceImpl(DevicePersistencePort devices, DeviceIncidentPersistencePort incidents,
                                   SensorFeedStatePort feeds, SensingEventPublisherPort events,
                                   TransactionOperations transactions, Clock clock, Duration grace) {
        this.devices = Objects.requireNonNull(devices);
        this.incidents = Objects.requireNonNull(incidents);
        this.feeds = Objects.requireNonNull(feeds);
        this.events = Objects.requireNonNull(events);
        this.transactions = Objects.requireNonNull(transactions);
        this.clock = Objects.requireNonNull(clock);
        this.grace = Objects.requireNonNull(grace);
    }

    @Override
    public int detectSilentDevices() {
        Instant now = clock.instant();
        int marked = 0;
        for (Device device : devices.findSilentSince(now, grace)) {
            if (Boolean.TRUE.equals(transactions.execute(status -> markUnreachable(device, now)))) {
                marked++;
                // The space lost its trusted state: when the sensor comes back, its state has to be
                // confirmed again even if it is the same one.
                feeds.reset(device.getId());
            }
        }
        return marked;
    }

    private boolean markUnreachable(Device device, Instant now) {
        if (!devices.markUnreachable(device, now)) {
            return false;
        }
        if (!incidents.existsOpen(device.getId(), IncidentType.NO_HEARTBEAT)) {
            incidents.save(DeviceIncident.open(device.getInstitutionId(), device.getParkingLotId(), device.getId(),
                    device.getHardwareId(), IncidentType.NO_HEARTBEAT, null, null,
                    "No report since " + (device.getLastSeenAt() == null
                            ? "its registration" : device.getLastSeenAt()) + ".", now));
        }
        if (device.getType() == DeviceType.SPACE_SENSOR && device.getSpaceId() != null) {
            events.publishSensorUnreachable(device.getInstitutionId(), device.getParkingLotId(), device.getSpaceId(),
                    device.getId(), gatewayIsDown(device, now), now);
        }
        return true;
    }

    private boolean gatewayIsDown(Device sensor, Instant now) {
        return sensor.getGatewayId() != null && devices.findById(sensor.getGatewayId())
                .map(gateway -> gateway.getStatus() == DeviceStatus.UNREACHABLE || gateway.isOverdue(now, grace))
                .orElse(false);
    }
}
