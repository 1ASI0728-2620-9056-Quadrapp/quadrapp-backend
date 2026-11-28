package com.upc.quadrapp.platform.application;

import com.upc.quadrapp.parkingsensing.interfaces.acl.ParkingSensingContextFacade.InventoryDeviceView;

import java.time.Instant;
import java.util.List;

public record PlatformOverview(Instant serverTime, long institutions, long activeInstitutions,
                               long onboardingInstitutions, long parkingLots, Counts occupancy, DeviceCounts devices,
                               List<Alert> alerts, List<InstitutionRow> institutionRows) {

    /** Unknown spaces never count as free. */
    public record Counts(long capacity, long free, long occupied, long unknown) {

        static final Counts NONE = new Counts(0, 0, 0, 0);

        Counts plus(Counts other) {
            return new Counts(capacity + other.capacity, free + other.free, occupied + other.occupied,
                    unknown + other.unknown);
        }
    }

    /** {@code withIssues} includes the {@code unreachable} and the low-battery ones. */
    public record DeviceCounts(long total, long healthy, long withIssues, long unreachable, long lowBattery) {

        static DeviceCounts of(List<InventoryDeviceView> devices) {
            long unreachable = devices.stream().filter(device -> "UNREACHABLE".equals(device.status())).count();
            long lowBattery = devices.stream().filter(device -> "LOW_BATTERY".equals(device.status())).count();
            return new DeviceCounts(devices.size(), devices.size() - unreachable - lowBattery,
                    unreachable + lowBattery, unreachable, lowBattery);
        }
    }

    /** A device without communication; gateways first. */
    public record Alert(Long deviceId, String hardwareId, String type, Long institutionId, String institutionName,
                        Long parkingLotId, String parkingLotName, Instant lastSeenAt) {}

    public record InstitutionRow(Long id, String name, String status, Counts occupancy, DeviceCounts devices,
                                 List<LotRow> parkingLots) {}

    public record LotRow(Long id, String name, boolean active, Counts occupancy, DeviceCounts devices) {}
}
