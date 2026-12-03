package com.upc.quadrapp.parkingconfiguration.domain.model.commands;

/**
 * Publishes the current layout of a parking lot as its next layout version. When
 * {@code baseVersion} is present, the publication only happens if it is still the current
 * layout version; a {@code null} base publishes whatever the current version is.
 */
public record PublishLayoutCommand(Long parkingLotId, Integer baseVersion)
{
    public PublishLayoutCommand {
        if (parkingLotId == null || parkingLotId <= 0) {
            throw new IllegalArgumentException("parkingLotId must be positive.");
        }
        if (baseVersion != null && baseVersion < 0) {
            throw new IllegalArgumentException("baseVersion must not be negative.");
        }
    }

    public PublishLayoutCommand(Long parkingLotId) {
        this(parkingLotId, null);
    }
}
