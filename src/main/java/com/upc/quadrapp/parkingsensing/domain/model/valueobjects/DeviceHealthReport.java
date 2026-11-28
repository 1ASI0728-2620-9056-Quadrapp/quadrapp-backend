package com.upc.quadrapp.parkingsensing.domain.model.valueobjects;

import com.upc.quadrapp.parkingsensing.domain.model.aggregates.Device;

import java.time.Instant;
import java.util.List;

/** Devices of a parking lot with the label of their space, read at {@code serverTime} (TS10). */
public record DeviceHealthReport(Instant serverTime, List<Entry> devices) {

    /** {@code status} already counts a device that stopped reporting as UNREACHABLE. */
    public record Entry(Device device, DeviceStatus status, String spaceLabel) {}
}
