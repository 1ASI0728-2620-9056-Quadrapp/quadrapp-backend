package com.upc.quadrapp.analytics.infrastructure.acl;

import com.upc.quadrapp.analytics.application.internal.outboundservices.acl.ParkingLotAccessPort;
import com.upc.quadrapp.iam.interfaces.acl.IamContextFacade;
import com.upc.quadrapp.parkingconfiguration.interfaces.acl.ParkingConfigurationContextFacade;
import com.upc.quadrapp.parkingconfiguration.interfaces.acl.ParkingConfigurationContextFacade.ParkingLotView;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

/** Anticorruption layer to IAM and Parking Configuration for the access checks of Analytics. */
@Component
public class ParkingLotAccessAdapter implements ParkingLotAccessPort {

    private static final Set<String> STAFF_ROLES = Set.of("ADMIN", "OPERATOR", "PLATFORM_ADMIN");

    private final ParkingConfigurationContextFacade configuration;
    private final IamContextFacade iam;

    public ParkingLotAccessAdapter(ParkingConfigurationContextFacade configuration, IamContextFacade iam) {
        this.configuration = configuration;
        this.iam = iam;
    }

    @Override
    public Optional<Long> readableParkingLotInstitution(Long parkingLotId) {
        return configuration.findReadableParkingLot(parkingLotId).map(ParkingLotView::institutionId);
    }

    @Override
    public Optional<Long> readableParkingLotOfZone(Long zoneId) {
        return configuration.findReadableParkingLotOfZone(zoneId).map(ParkingLotView::id);
    }

    @Override
    public int accuracyMarginPct(Long institutionId, Long parkingLotId) {
        Instant now = Instant.now();
        return configuration.findPredictionConfiguration(institutionId, parkingLotId, now, now.plusSeconds(1))
                .map(ParkingConfigurationContextFacade.PredictionConfigurationView::accuracyMarginPct)
                .orElseThrow(() -> new IllegalStateException("Parking lot configuration not found."));
    }

    @Override
    public boolean currentUserIsStaff() {
        return STAFF_ROLES.contains(iam.getCurrentUser().role());
    }
}
