package com.upc.quadrapp.notifications.application.internal.outboundservices.acl;

import java.util.Optional;

/** Parking lots as Notifications sees them. */
public interface ParkingLotDirectoryPort {

    /** The institution of the parking lot if the authenticated user can read it. */
    Optional<Long> readableParkingLotInstitution(Long parkingLotId);

    /** Name for alert texts; internal read without caller check. */
    Optional<String> nameOf(Long parkingLotId);
}
