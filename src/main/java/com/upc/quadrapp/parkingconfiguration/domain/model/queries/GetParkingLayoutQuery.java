package com.upc.quadrapp.parkingconfiguration.domain.model.queries;

public record GetParkingLayoutQuery(Long parkingLotId) {

    public GetParkingLayoutQuery {
        if (parkingLotId == null || parkingLotId <= 0) {
            throw new IllegalArgumentException(
                    "parkingLotId must be positive."
            );
        }
    }
}
