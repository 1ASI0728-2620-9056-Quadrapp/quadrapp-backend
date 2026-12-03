package com.upc.quadrapp.prediction.interfaces.rest.resources;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.upc.quadrapp.prediction.domain.model.valueobjects.NextAvailability;

import java.time.Instant;

/** {@code minMinutes} and {@code maxMinutes} come only with an estimate; {@code reason} only without one. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NextAvailabilityResource(
        boolean available,
        Integer minMinutes,
        Integer maxMinutes,
        String reason,
        Instant serverTime
) {
    public static NextAvailabilityResource from(NextAvailability availability, Instant serverTime) {
        return new NextAvailabilityResource(
                availability.available(),
                availability.minMinutes(),
                availability.maxMinutes(),
                availability.reason() == null ? null : availability.reason().name(),
                serverTime
        );
    }
}
