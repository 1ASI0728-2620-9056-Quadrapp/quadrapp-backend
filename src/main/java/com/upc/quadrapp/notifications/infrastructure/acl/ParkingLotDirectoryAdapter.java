package com.upc.quadrapp.notifications.infrastructure.acl;

import com.upc.quadrapp.notifications.application.internal.outboundservices.acl.ParkingLotDirectoryPort;
import com.upc.quadrapp.parkingconfiguration.interfaces.acl.ParkingConfigurationContextFacade;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Anticorruption layer to Parking Configuration. */
@Component
public class ParkingLotDirectoryAdapter implements ParkingLotDirectoryPort {

    private final ParkingConfigurationContextFacade configuration;

    public ParkingLotDirectoryAdapter(ParkingConfigurationContextFacade configuration) {
        this.configuration = configuration;
    }

    @Override
    public Optional<Long> readableParkingLotInstitution(Long parkingLotId) {
        return configuration.findReadableParkingLot(parkingLotId)
                .map(ParkingConfigurationContextFacade.ParkingLotView::institutionId);
    }

    @Override
    public Optional<String> nameOf(Long parkingLotId) {
        return configuration.parkingLotNameOf(parkingLotId);
    }
}
