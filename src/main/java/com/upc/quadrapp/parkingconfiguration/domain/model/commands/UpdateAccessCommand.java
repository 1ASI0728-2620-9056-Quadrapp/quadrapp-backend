package com.upc.quadrapp.parkingconfiguration.domain.model.commands;

import com.upc.quadrapp.parkingconfiguration.domain.model.valueobjects.AccessType;

/**
 * Partial update of an access: its name, its type or whether it feeds the flow counting. A
 * {@code null} field keeps its current value.
 */
public record UpdateAccessCommand(Long accessId, String name, AccessType type, Boolean flowCountingEnabled)
{
    public UpdateAccessCommand {
        if (accessId == null || accessId <= 0) {
            throw new IllegalArgumentException("accessId must be positive.");
        }
    }
}
