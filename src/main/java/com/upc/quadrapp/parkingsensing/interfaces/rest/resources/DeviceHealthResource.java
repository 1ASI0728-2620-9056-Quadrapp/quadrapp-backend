package com.upc.quadrapp.parkingsensing.interfaces.rest.resources;

import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.DeviceHealthReport;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.DeviceStatus;
import com.upc.quadrapp.parkingsensing.domain.model.valueobjects.DeviceType;

import java.time.Instant;
import java.util.List;

/** Contract of the mobile inventory ({@code GET /devices/health}). */
public record DeviceHealthResource(Instant serverTime, List<Entry> devices) {

    public record Entry(Long id, String hardwareId, DeviceType type, DeviceStatus status, Integer batteryPct,
                        Instant lastSeenAt, int expectedReportIntervalSec, Boolean directional, Long gatewayId,
                        Long spaceId, Long accessId, String spaceLabel) {}

    public static DeviceHealthResource from(DeviceHealthReport report) {
        return new DeviceHealthResource(report.serverTime(), report.devices().stream()
                .map(entry -> new Entry(entry.device().getId(), entry.device().getHardwareId(),
                        entry.device().getType(), entry.status(), entry.device().getBatteryPct(),
                        entry.device().getLastSeenAt(), entry.device().getReportIntervalSeconds(),
                        entry.device().getDirectional(), entry.device().getGatewayId(),
                        entry.device().getSpaceId(), entry.device().getAccessId(), entry.spaceLabel()))
                .toList());
    }
}
