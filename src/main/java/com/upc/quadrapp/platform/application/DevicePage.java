package com.upc.quadrapp.platform.application;

import java.time.Instant;
import java.util.List;

/** One page of the global inventory; the counts cover every device that matches the filters. */
public record DevicePage(Instant serverTime, int page, int size, long totalItems,
                         PlatformOverview.DeviceCounts counts, List<Item> items) {

    public record Item(Long id, String hardwareId, String type, String status, Long institutionId,
                       String institutionName, Long parkingLotId, String parkingLotName, Long gatewayId,
                       Long spaceId, String spaceLabel, Long accessId, String accessName, Integer batteryPct,
                       String firmwareVersion, Instant lastSeenAt, Instant registeredAt) {}
}
