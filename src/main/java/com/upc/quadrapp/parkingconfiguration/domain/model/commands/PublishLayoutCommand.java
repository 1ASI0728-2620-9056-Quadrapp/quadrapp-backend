package com.upc.quadrapp.parkingconfiguration.domain.model.commands;

/** Publishes the current layout of a parking lot as its next layout version. */
public record PublishLayoutCommand(Long parkingLotId)
{
    public PublishLayoutCommand {
        if (parkingLotId == null || parkingLotId <= 0) {
            throw new IllegalArgumentException("parkingLotId must be positive.");
        }
    }
}
