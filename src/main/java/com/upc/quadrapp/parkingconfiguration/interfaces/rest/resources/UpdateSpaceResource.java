package com.upc.quadrapp.parkingconfiguration.interfaces.rest.resources;

import com.upc.quadrapp.parkingconfiguration.domain.model.valueobjects.SpaceType;
import jakarta.validation.constraints.Size;

/** Partial update of a parking space: only the fields sent change. */
public record UpdateSpaceResource(@Size(max = 20) String label,
                                  SpaceType type,
                                  Boolean active) {}
