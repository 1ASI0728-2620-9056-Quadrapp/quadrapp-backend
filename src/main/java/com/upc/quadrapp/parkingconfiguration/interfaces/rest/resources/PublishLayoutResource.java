package com.upc.quadrapp.parkingconfiguration.interfaces.rest.resources;

import jakarta.validation.constraints.PositiveOrZero;

/** Optional body of a layout publication: the layout version the administrator edited. */
public record PublishLayoutResource(@PositiveOrZero Integer baseVersion) {}
