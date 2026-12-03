package com.upc.quadrapp.parkingsensing.domain.model.events;

import java.time.Instant;

/**
 * A space sensor stopped reporting, so the state of its space can no longer be trusted (TS10,
 * scenario 2). {@code gatewayDown} tells whether its whole gateway is silent.
 */
public record SensorBecameUnreachable(
        Long deviceId,
        Long tenantId,
        Long parkingLotId,
        Long spaceId,
        boolean gatewayDown,
        Instant detectedAt
) {}
