package com.upc.quadrapp.analytics.application.internal.accesscontrol;

import com.upc.quadrapp.analytics.application.internal.outboundservices.acl.ParkingLotAccessPort;
import com.upc.quadrapp.analytics.domain.model.exceptions.AnalyticsNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * The access rule of every analysis: only the parking staff may read them (drivers get 403), and
 * a parking lot of another institution reads as missing (404).
 */
@Component
public class ParkingStaffAccess {

    private final ParkingLotAccessPort parkingLots;

    public ParkingStaffAccess(ParkingLotAccessPort parkingLots) {
        this.parkingLots = parkingLots;
    }

    /** The institution of the parking lot, once the authenticated user is allowed to read it. */
    public Long requireReadableLot(Long parkingLotId) {
        if (!parkingLots.currentUserIsStaff()) {
            throw new AccessDeniedException("Analytics is only available to the parking staff.");
        }
        return parkingLots.readableParkingLotInstitution(parkingLotId)
                .orElseThrow(() -> new AnalyticsNotFoundException("Parking lot not found."));
    }
}
