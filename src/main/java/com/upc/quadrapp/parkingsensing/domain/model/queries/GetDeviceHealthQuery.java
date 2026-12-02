package com.upc.quadrapp.parkingsensing.domain.model.queries;

public record GetDeviceHealthQuery(Long parkingLotId) {
    public GetDeviceHealthQuery {
        if (parkingLotId == null || parkingLotId <= 0) throw new IllegalArgumentException("lotId must be positive.");
    }
}
