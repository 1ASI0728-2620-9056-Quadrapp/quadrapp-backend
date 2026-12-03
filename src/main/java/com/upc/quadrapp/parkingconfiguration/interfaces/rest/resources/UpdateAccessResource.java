package com.upc.quadrapp.parkingconfiguration.interfaces.rest.resources;

import com.upc.quadrapp.parkingconfiguration.domain.model.valueobjects.AccessType;
import jakarta.validation.constraints.Size;

/** Partial update of an access: only the fields sent change. */
public record UpdateAccessResource(@Size(max = 60) String name,
                                   AccessType type,
                                   Boolean flowCountingEnabled) {}
