package com.upc.quadrapp.occupancy.domain.model.commands;

import com.upc.quadrapp.occupancy.domain.model.valueobjects.UnknownReason;

import java.time.Instant;
import java.util.Objects;

/** The state of a space can no longer be trusted since {@code at}. */
public record MarkSpaceUnknownCommand(Long institutionId, Long parkingLotId, Long spaceId, UnknownReason reason,
                                      Instant at) {
    public MarkSpaceUnknownCommand {
        Objects.requireNonNull(institutionId);
        Objects.requireNonNull(parkingLotId);
        Objects.requireNonNull(spaceId);
        Objects.requireNonNull(reason);
        Objects.requireNonNull(at);
    }
}
