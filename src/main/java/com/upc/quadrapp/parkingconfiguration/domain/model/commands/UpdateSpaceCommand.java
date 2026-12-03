package com.upc.quadrapp.parkingconfiguration.domain.model.commands;

import com.upc.quadrapp.parkingconfiguration.domain.model.valueobjects.SpaceType;

/**
 * Partial update of a parking space: its label, its type or whether it is active. A {@code null}
 * field keeps its current value, and at least one field must be sent.
 */
public record UpdateSpaceCommand(Long spaceId, String label, SpaceType type, Boolean active)
{
    public UpdateSpaceCommand {
        if (spaceId == null || spaceId <= 0) {
            throw new IllegalArgumentException("spaceId must be positive.");
        }
        if (label == null && type == null && active == null) {
            throw new IllegalArgumentException("Send at least one of label, type or active.");
        }
    }
}
