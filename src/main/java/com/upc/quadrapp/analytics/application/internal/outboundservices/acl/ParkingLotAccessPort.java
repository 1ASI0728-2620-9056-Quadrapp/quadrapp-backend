package com.upc.quadrapp.analytics.application.internal.outboundservices.acl;

import java.util.Optional;

/** Parking lots the authenticated user can read, as seen by Analytics. */
public interface ParkingLotAccessPort {

    /** The institution of the parking lot, if the user can read it; empty for a missing lot or one of another institution. */
    Optional<Long> readableParkingLotInstitution(Long parkingLotId);

    /** The parking lot that holds the zone, if the user can read it. */
    Optional<Long> readableParkingLotOfZone(Long zoneId);

    /** The accuracy margin (percentage points) configured for the parking lot. */
    int accuracyMarginPct(Long institutionId, Long parkingLotId);

    /** Whether the authenticated user belongs to the parking staff (ADMIN, OPERATOR) or the platform team. */
    boolean currentUserIsStaff();
}
