package com.upc.quadrapp.parkingsensing.application.internal.commandservices;

import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.configuration.ParkingConfigurationLookupPort;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.events.SensingEventPublisherPort;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.persistence.*;
import com.upc.quadrapp.parkingsensing.application.internal.outboundservices.readings.*;

import com.upc.quadrapp.parkingsensing.domain.model.aggregates.Device;
import com.upc.quadrapp.parkingsensing.domain.model.commands.ProcessSensorReadingCommand;
import com.upc.quadrapp.parkingsensing.domain.model.entities.DeviceIncident;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.*;
import com.upc.quadrapp.parkingsensing.domain.services.SensorReadingCommandService;

import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

public class SensorReadingCommandServiceImpl implements SensorReadingCommandService {

    private final TrustedReadingSourcePort trustedSources;
    private final ReadingProcessingPort processing;
    private final DevicePersistencePort devices;
    private final DeviceIncidentPersistencePort incidents;
    private final ParkingConfigurationLookupPort configuration;
    private final SensorFeedStatePort feeds;
    private final SensingEventPublisherPort events;
    private final TransactionOperations transactions;
    private final Clock clock;

    public SensorReadingCommandServiceImpl(
            TrustedReadingSourcePort trustedSources,
            ReadingProcessingPort processing,
            DevicePersistencePort devices,
            DeviceIncidentPersistencePort incidents,
            ParkingConfigurationLookupPort configuration,
            SensorFeedStatePort feeds,
            SensingEventPublisherPort events,
            TransactionOperations transactions,
            Clock clock
    ) {
        this.trustedSources = Objects.requireNonNull(trustedSources);
        this.processing = Objects.requireNonNull(processing);
        this.devices = Objects.requireNonNull(devices);
        this.incidents = Objects.requireNonNull(incidents);
        this.configuration = Objects.requireNonNull(configuration);
        this.feeds = Objects.requireNonNull(feeds);
        this.events = Objects.requireNonNull(events);
        this.transactions = Objects.requireNonNull(transactions);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public SensorReadingResult handle(
            ProcessSensorReadingCommand command
    ) {
        SensorReading reading = command.reading();

        trustedSources.requireTrustedSource(
                command.institutionId(),
                reading
        );

        return processing.processOnce(
                command.institutionId(),
                reading.hardwareId(),
                reading.eventId(),
                () -> processReading(
                        command.institutionId(),
                        reading
                )
        );
    }

    private SensorReadingResult processReading(
            Long institutionId,
            SensorReading reading
    ) {
        Device device = devices.findByHardwareId(
                reading.hardwareId()
        ).orElse(null);

        if (device == null) {
            throw new IllegalArgumentException(
                    "Unknown device."
            );
        }

        if (!device.getInstitutionId().equals(institutionId)) {
            throw new SecurityException(
                    "Device belongs to another institution."
            );
        }

        if (device.getStatus() == DeviceStatus.DECOMMISSIONED) {
            throw new IllegalStateException(
                    "Decommissioned device cannot report."
            );
        }

        configuration.requireParkingLot(
                institutionId,
                device.getParkingLotId()
        );

        validateReadingKind(device, reading);

        return transactions.execute(status -> recordReading(institutionId, device, reading));
    }

    /**
     * Saves the accepted reading and publishes its domain events in one transaction, so the
     * events are stored in the event publication registry with it (transactional outbox).
     * Validation runs before this transaction: an incident registered for a rejected reading
     * is kept even though the reading fails.
     */
    private SensorReadingResult recordReading(
            Long institutionId,
            Device device,
            SensorReading reading
    ) {
        DeviceStatus previousStatus = device.getStatus();

        if (!device.recordReport(
                reading.readingAt(),
                reading.batteryPercent(),
                configuration.lowBatteryThresholdPct(device.getParkingLotId())
        )) {
            return new SensorReadingResult(
                    ReadingOutcome.OUT_OF_ORDER,
                    null,
                    null
            );
        }

        devices.save(device);

        if (device.getStatus() == DeviceStatus.LOW_BATTERY
                && previousStatus != DeviceStatus.LOW_BATTERY
                && !incidents.existsOpen(device.getId(), IncidentType.LOW_BATTERY)) {
            registerIncident(
                    institutionId,
                    device.getParkingLotId(),
                    device.getId(),
                    device.getHardwareId(),
                    IncidentType.LOW_BATTERY,
                    "Battery at " + device.getBatteryPct() + "%."
            );
        }

        if (reading.kind() == ReadingKind.HEARTBEAT) {
            return new SensorReadingResult(
                    ReadingOutcome.HEARTBEAT_ACCEPTED,
                    null,
                    null
            );
        }

        if (reading.kind() == ReadingKind.PASS) {
            events.publishPassageDetection(
                    institutionId,
                    device.getParkingLotId(),
                    device.getAccessId(),
                    device.getId(),
                    reading.eventId(),
                    reading.direction(),
                    reading.readingAt()
            );

            return new SensorReadingResult(
                    ReadingOutcome.PASSAGE_RECORDED,
                    null,
                    reading.direction()
            );
        }

        int minimumSeconds = configuration.minimumDetectionSeconds(
                institutionId,
                device.getParkingLotId(),
                reading.state()
        );

        if (minimumSeconds <= 0) {
            throw new IllegalStateException(
                    "Invalid minimum detection time."
            );
        }

        SensorReadingResult result = feeds.accept(
                device.getId(),
                minimumSeconds,
                reading
        );

        if (result.outcome() == ReadingOutcome.CONFIRMED) {
            events.publishSpaceDetection(
                    institutionId,
                    device.getParkingLotId(),
                    device.getSpaceId(),
                    device.getId(),
                    reading.eventId(),
                    result.confirmedState(),
                    reading.readingAt()
            );
        }

        return result;
    }

    private void validateReadingKind(
            Device device,
            SensorReading reading
    ) {
        boolean valid = switch (reading.kind()) {

            case SPACE ->
                    device.getType() == DeviceType.SPACE_SENSOR &&
                            device.getStatus() != DeviceStatus.DECOMMISSIONED &&
                            device.getSpaceId() != null;

            case PASS ->
                    device.getType() == DeviceType.PASS_SENSOR &&
                            device.getStatus() != DeviceStatus.DECOMMISSIONED &&
                            device.getAccessId() != null;

            case HEARTBEAT -> true;
        };

        if (!valid) {
            // Retries of a rejected reading do not open more incidents while one is still open.
            if (!incidents.existsOpen(device.getId(), IncidentType.UNMAPPED_SENSOR)) {
                registerIncident(
                        device.getInstitutionId(),
                        device.getParkingLotId(),
                        device.getId(),
                        device.getHardwareId(),
                        IncidentType.UNMAPPED_SENSOR,
                        "Reading kind does not match device assignment."
                );
            }

            throw new IllegalStateException(
                    "Reading not allowed for device assignment."
            );
        }
    }

    private void registerIncident(
            Long institutionId,
            Long parkingLotId,
            Long deviceId,
            String hardwareId,
            IncidentType type,
            String details
    ) {
        incidents.save(
                DeviceIncident.open(
                        institutionId,
                        parkingLotId,
                        deviceId,
                        hardwareId,
                        type,
                        null,
                        null,
                        details,
                        Instant.now(clock)
                )
        );
    }
}
