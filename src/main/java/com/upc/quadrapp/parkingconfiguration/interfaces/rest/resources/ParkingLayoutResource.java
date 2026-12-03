package com.upc.quadrapp.parkingconfiguration.interfaces.rest.resources;

import com.upc.quadrapp.parkingconfiguration.domain.model.valueobjects.AccessType;
import com.upc.quadrapp.parkingconfiguration.domain.model.valueobjects.SpaceType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * The layout of a parking lot (report 5.2): zones, levels, active spaces and accesses, with the
 * layout version that is also its {@code ETag}. It carries no space status.
 */
public record ParkingLayoutResource(Long parkingLotId, int layoutVersion, Instant publishedAt,
        List<ZoneLayoutResource> zones, List<AccessLayoutResource> accesses) {

    public record ZoneLayoutResource(Long zoneId, String name, int capacity, List<LevelLayoutResource> levels) {}

    public record LevelLayoutResource(Long levelId, String name, List<SpaceLayoutResource> spaces) {}

    public record SpaceLayoutResource(Long spaceId, String label, SpaceType type, BigDecimal x, BigDecimal y) {}

    public record AccessLayoutResource(Long accessId, String name, AccessType type, boolean flowCountingEnabled) {}
}
