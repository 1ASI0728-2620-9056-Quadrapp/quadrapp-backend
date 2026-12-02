package com.upc.quadrapp.occupancy.interfaces.events;

import com.upc.quadrapp.occupancy.domain.model.commands.MarkSpaceUnknownCommand;
import com.upc.quadrapp.occupancy.domain.model.valueobjects.UnknownReason;
import com.upc.quadrapp.parkingsensing.domain.model.events.SensorBecameUnreachable;
import com.upc.quadrapp.occupancy.domain.model.commands.RecordSensorEventCommand;
import com.upc.quadrapp.occupancy.domain.model.valueobjects.OccupancyEventType;
import com.upc.quadrapp.occupancy.domain.services.OccupancyCommandService;
import com.upc.quadrapp.parkingsensing.domain.model.events.SensorStateChanged;
import com.upc.quadrapp.parkingsensing.domain.model.events.VehiclePassageDetected;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer for the events of Parking Sensing.
 * <p>
 * Each event arrives after the Sensing transaction commits, in a new transaction. Until the
 * handler completes, the publication stays incomplete in the registry; a failed or stuck one is
 * delivered again by the retry job (with an attempt limit), and duplicates are dropped by
 * {@code eventId}.
 */
@Component
public class SensingEventListener {

    private final OccupancyCommandService commands;

    public SensingEventListener(OccupancyCommandService commands) {
        this.commands = commands;
    }

    @ApplicationModuleListener
    public void on(SensorStateChanged event) {
        commands.handle(new RecordSensorEventCommand(
                event.tenantId(),
                event.parkingLotId(),
                event.deviceId(),
                event.spaceId(),
                null,
                event.eventId(),
                presenceOf(event.state()),
                event.detectedAt()
        ));
    }

    @ApplicationModuleListener
    public void on(VehiclePassageDetected event) {
        commands.handle(new RecordSensorEventCommand(
                event.tenantId(),
                event.parkingLotId(),
                event.deviceId(),
                null,
                event.accessPointId(),
                event.eventId(),
                passageOf(event.direction()),
                event.detectedAt()
        ));
    }

    /** A silent sensor leaves its space UNKNOWN (TS10, scenario 2): it never counts as free. */
    @ApplicationModuleListener
    public void on(SensorBecameUnreachable event) {
        commands.handle(new MarkSpaceUnknownCommand(
                event.tenantId(),
                event.parkingLotId(),
                event.spaceId(),
                event.gatewayDown() ? UnknownReason.GATEWAY_OFFLINE : UnknownReason.SENSOR_FAULT,
                event.detectedAt()
        ));
    }

    // Exhaustive switches without default: a new state or direction does not compile until it
    // is translated here, and a missing one is rejected instead of being read as FREE or OUT.
    private static OccupancyEventType presenceOf(SensorStateChanged.State state) {
        return switch (state) {
            case OCCUPIED -> OccupancyEventType.OCCUPIED;
            case FREE -> OccupancyEventType.FREED;
            case null -> throw new IllegalArgumentException("Sensor state is required.");
        };
    }

    private static OccupancyEventType passageOf(VehiclePassageDetected.Direction direction) {
        return switch (direction) {
            case IN -> OccupancyEventType.ENTRY;
            case OUT -> OccupancyEventType.EXIT;
            case null -> throw new IllegalArgumentException("Passage direction is required.");
        };
    }
}
